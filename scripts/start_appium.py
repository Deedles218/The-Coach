"""Start a local background Appium server, returning only once it is ready."""
import http.client
import json
import os
import socket
import subprocess
import sys
import time


def ready(port, timeout):
    connection = http.client.HTTPConnection("127.0.0.1", port, timeout=timeout)
    try:
        connection.request("GET", "/status")
        response = connection.getresponse()
        if response.status != 200:
            return False
        payload = json.load(response)
        value = payload.get("value") if isinstance(payload, dict) else None
        return isinstance(value, dict) and value.get("ready") is True
    except (OSError, ValueError, http.client.HTTPException):
        return False
    finally:
        connection.close()


def start(port, timeout=120):
    if not 1 <= port <= 65535:
        raise ValueError("Invalid APPIUM_PORT")
    # Never reuse a different job's already running server, even if it is ready.
    with socket.socket() as probe:
        probe.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
        probe.bind(("127.0.0.1", port))
    process = subprocess.Popen(["appium", "--address", "127.0.0.1", "--port", str(port),
                                "--base-path", "/", "--log-level", "warn"], stdin=subprocess.DEVNULL)
    try:
        deadline = time.monotonic() + timeout
        while process.poll() is None:
            remaining = deadline - time.monotonic()
            if remaining <= 0:
                raise TimeoutError("Appium did not become ready")
            if ready(port, min(1, remaining)) and process.poll() is None:
                return process.pid
            try:
                process.wait(timeout=min(0.25, remaining))
            except subprocess.TimeoutExpired:
                continue
        raise RuntimeError(f"Appium exited during startup (code {process.returncode})")
    except BaseException:
        if process.poll() is None:
            process.terminate()
            try:
                process.wait(timeout=5)
            except subprocess.TimeoutExpired:
                process.kill()
                process.wait()
        raise


if __name__ == "__main__":
    try:
        port = int(os.environ.get("APPIUM_PORT", "4723"))
        pid = start(port)
        print(f"Appium ready at http://127.0.0.1:{port}/ (pid {pid})")
    except (ValueError, OSError, RuntimeError) as error:
        sys.exit(f"Appium startup failed ({type(error).__name__})")
