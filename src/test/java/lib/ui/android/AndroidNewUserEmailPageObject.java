package lib.ui.android;

import lib.EmailTestMailbox;
import lib.ui.MainPageObject;
import io.qameta.allure.Allure;
import io.qameta.allure.Step;
import org.openqa.selenium.remote.RemoteWebDriver;
import java.util.Set;

/** Completes the required email only for a newly created test user's onboarding. */
public final class AndroidNewUserEmailPageObject extends MainPageObject {
    public AndroidNewUserEmailPageObject(RemoteWebDriver driver) { super(driver); }

    @Step("Confirm the independent mailbox of a newly created QA profile")
    public void confirmNewMailbox() {
        AndroidEmailEnforcementPageObject form = AndroidEmailEnforcementPageObject.forRelease(driver, "en");
        try {
            EmailTestMailbox mailbox = EmailTestMailbox.create();
            Set<String> before = mailbox.messageIds();
            form.enterEmail(mailbox.address());
            form.submit();
            form.assertSingleOtp(mailbox.address());
            String code;
            try {
                code = mailbox.awaitCodeAfter(before);
            } catch (IllegalStateException missingMail) {
                if (!"No new email containing an OTP reached the test mailbox".equals(missingMail.getMessage())) throw missingMail;
                Allure.addAttachment("New-user email delivery", "The initial email did not arrive within 60 seconds. One explicit UI resend follows.");
                form.waitForResendReady();
                Set<String> beforeResend = mailbox.messageIds();
                long boundary = form.resendLinkingCode(mailbox.address());
                code = mailbox.awaitCodeAfter(beforeResend, boundary);
            }
            form.typeSecurityCode(code);
            form.assertConfirmationLayout();
            form.closeOtpConfirmationIfPresent();
        } catch (RuntimeException | AssertionError failure) {
            throw failure;
        } catch (Exception failure) {
            throw new IllegalStateException("New-user mailbox confirmation failed: " + failure.getClass().getSimpleName());
        }
    }
}
