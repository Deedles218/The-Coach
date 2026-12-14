import io
import socket
import subprocess
import unittest
from unittest.mock import patch

import start_appium as launcher


class AppiumStartupTests(unittest.TestCase):
    def test_busy_port_does_not_reuse_or_stop_an_existing_server(self):
        with socket.socket() as server, patch.object(subprocess, "Popen") as spawn:
            server.bind(("127.0.0.1", 0))
            server.listen()
            with self.assertRaises(OSError):
                launcher.start(server.getsockname()[1])
            spawn.assert_not_called()

    def test_only_a_boolean_ready_from_a_successful_status_is_accepted(self):
        for code, body, expected in ((200, b'{"value":{"ready":true}}', True),
                                     (503, b'{"value":{"ready":true}}', False),
                                     (200, b'{"value":{"ready":"true"}}', False),
                                     (200, b'{"value":null}', False), (200, b'broken', False)):
            with self.subTest(code=code, body=body), patch("http.client.HTTPConnection") as connect:
                response = io.BytesIO(body)
                response.status = code
                connect.return_value.getresponse.return_value = response
                self.assertIs(expected, launcher.ready(4723, 1))
                connect.return_value.close.assert_called_once()

    def start_on_free_port(self, **options):
        with socket.socket() as probe:
            probe.bind(("127.0.0.1", 0))
            port = probe.getsockname()[1]
        return launcher.start(port, **options)

    @patch("subprocess.Popen")
    def test_waits_for_ready_and_keeps_its_own_process_running(self, spawn):
        child = spawn.return_value
        child.poll.return_value = None
        child.wait.side_effect = subprocess.TimeoutExpired("appium", 0.25)
        with patch.object(launcher, "ready", side_effect=[False, True]) as status:
            self.assertEqual(child.pid, self.start_on_free_port())
            self.assertEqual(2, status.call_count)
        child.terminate.assert_not_called()

    @patch("subprocess.Popen")
    def test_exited_process_cannot_report_success(self, spawn):
        spawn.return_value.poll.return_value = 1
        with self.assertRaises(RuntimeError):
            self.start_on_free_port()
        spawn.return_value.terminate.assert_not_called()

    @patch("subprocess.Popen")
    def test_timeout_stops_only_the_started_process(self, spawn):
        spawn.return_value.poll.return_value = None
        with self.assertRaises(TimeoutError):
            self.start_on_free_port(timeout=0)
        spawn.return_value.terminate.assert_called_once()
        spawn.return_value.wait.assert_called_once()
