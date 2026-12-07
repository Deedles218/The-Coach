"""Exercise the iOS pre-Daily session against a real temporary URL-cache database."""
from contextlib import closing
import io
import json
import sqlite3
import time
import unittest
from unittest.mock import Mock, patch

import check_program_selection_api as selection
from test_update_account import request_blob, UID


class IOSProgramCatalogSessionTests(unittest.TestCase):
    def create_session(self, token_uid=UID, expiry=None, api_uid=UID, email="fixture@example.invalid"):
        bundle = "com.vamapps.The-Coach"
        host = selection.BUNDLES[bundle][0]
        user = {"userdata": {"user_id": "ios_" + api_uid,
                              "connected_email": {"email": email, "verified": True, "user_confirmed": True}}}
        opener = Mock()
        response = io.BytesIO(json.dumps(user).encode())
        response.status = 200
        opener.open.return_value = response
        self.last_opener = opener

        def copy_data(device, app, relative, destination):
            self.assertEqual(bundle, app)
            if relative == "Library/com.amplitude.database":
                with closing(sqlite3.connect(destination)) as db, db:
                    db.execute("CREATE TABLE store(key TEXT,value TEXT)")
                    db.execute("INSERT INTO store VALUES('user_id',?)", (UID,))
            elif relative == "Library/Caches/" + bundle:
                destination.mkdir()
                with closing(sqlite3.connect(destination / "Cache.db")) as db, db:
                    db.execute("CREATE TABLE cfurl_cache_response(entry_ID INTEGER,request_key TEXT)")
                    db.execute("CREATE TABLE cfurl_cache_blob_data(entry_ID INTEGER,request_object BLOB)")
                    route = "/api/v1/coachprogram/catalog/v4/"
                    db.execute("INSERT INTO cfurl_cache_response VALUES(1,?)", (host + route,))
                    db.execute("INSERT INTO cfurl_cache_blob_data VALUES(1,?)",
                               (request_blob(uid=token_uid, expiry=expiry, host=host, path=route),))
            else:
                self.fail("Unexpected device read: " + relative)

        build = {"version": "1.16.0", "build": "3644"}
        env = {"COACH_PROGRAM_SELECTION_UID": UID, "COACH_PROGRAM_SELECTION_EMAIL": "fixture@example.invalid"}
        with patch.dict(selection.os.environ, env, clear=True), \
                patch.object(selection, "installed_build", return_value=build), \
                patch.object(selection, "copy_data", side_effect=copy_data), \
                patch.object(selection.urllib.request, "build_opener", return_value=opener):
            session = selection.Session("00008030-000929442E01802E", bundle, True)
        return session, opener

    def test_catalog_only_current_session_verifies_the_confirmed_account_before_daily(self):
        session, opener = self.create_session()
        self.assertEqual(UID, session.uid)
        self.assertTrue(session.read_only)
        self.assertEqual({"Authorization", "AppVersion", "BuildVersion", "X-Gender", "Language",
                          "User-Agent", "Cache-Control", "Content-Type"}, set(session.headers))
        request = opener.open.call_args.args[0]
        self.assertEqual("GET", request.get_method())
        self.assertEqual(session.host + "/api/v1/user/", request.full_url)
        opener.open.assert_called_once()

    def test_foreign_or_expired_catalog_token_cannot_start_api_account_verification(self):
        for options in ({"token_uid": "anotherIdentity123456789"}, {"expiry": time.time() - 1}):
            with self.assertRaisesRegex(RuntimeError, "No valid current-account"):
                self.create_session(**options)
            self.last_opener.open.assert_not_called()

    def test_valid_catalog_token_cannot_certify_another_backend_user(self):
        with self.assertRaisesRegex(AssertionError, "API identity differs"):
            self.create_session(api_uid="anotherBackendIdentity12345")

    def test_valid_catalog_token_cannot_certify_another_requested_email(self):
        with self.assertRaisesRegex(AssertionError, "COACH_PROGRAM_SELECTION_EMAIL"):
            self.create_session(email="another@example.invalid")


if __name__ == "__main__":
    unittest.main()
