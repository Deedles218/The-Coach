"""Prepare secret replacement once per Maven process, before streaming its output."""
import re


def log_redactor(env, props=None):
    secrets = [value for key, value in env.items()
               if key.upper().endswith(("_EMAIL", "_OTP", "_LINK", "_UID", "_TOKEN", "_PASSWORD", "_SECRET", "_API_KEY")) and len(value.strip()) > 1]
    for key, value in (props or {}).items():
        if key.lower().endswith((".email", ".otp", ".link", ".uid", ".token", ".password", ".secret", ".apikey")) and len(value.strip()) > 1:
            secrets.append(value)
    # The preflight trims configured identifiers; redact both forms, longest first.
    secrets = {secret for value in secrets for secret in (value, value.strip()) if len(secret) > 1}
    ordered = sorted(secrets, key=len, reverse=True)

    def redact(text):
        for secret in ordered:
            text = text.replace(secret, "<redacted>")
        text = re.sub(r"(?i)\b(Bearer|FirebaseToken|Authorization:\s*Basic)\s+[^\s,\"'<>]+", r"\1 [redacted]", text)
        text = re.sub(r"""(?i)((?:password|api[_-]?key|token|otp)["']?\s*[:=]\s*)("[^"\r\n]*"|'[^'\r\n]*'|[^\s,"'<>}&]+)""",
                      r"\1[redacted]", text)
        text = re.sub(r"\beyJ[\w-]+\.[\w-]+\.[\w-]+", "[redacted-jwt]", text)
        return re.sub(r"(?<![\w.+%-])[\w.+%-]+@[\w.-]+\.[A-Za-z]{2,}", "<redacted-email>", text)

    return redact
