package tests;

import io.qameta.allure.Allure;
import lib.EmailTestMailbox;
import lib.Platform;
import lib.SimulatorTestIdentity;
import lib.ui.ios.IOSEmailReleasePageObject;
import org.junit.Assert;
import org.junit.rules.ExternalResource;

import java.util.Set;

/** Opt-in email handling for fresh Him profiles. Keep TestData redaction active through teardown. */
public final class IOSNewUserEmail extends ExternalResource {
    private static final String ADDRESS = "coach.validEmailWithoutProgress";
    private static final String OTP = "coach.emailRelease.otp";
    private String previousAddress, previousOtp;
    private boolean redactionActive;
    private String linkedProfile;

    static boolean supported() {
        return Platform.getInstance().isIOS() && IOSEmailReleasePageObject.isHimProduction();
    }

    String currentProfile() {
        try {
            return SimulatorTestIdentity.currentUid();
        } catch (Exception failure) {
            if (failure instanceof InterruptedException) Thread.currentThread().interrupt();
            throw new IllegalStateException("Cannot identify the new iOS QA profile", failure);
        }
    }

    void continueToToday(IOSEmailReleasePageObject screen) {
        if (!screen.needsNewUserEmail()) return;
        String uid = currentProfile();
        if (!redactionActive) {
            previousAddress = System.getProperty(ADDRESS);
            previousOtp = System.getProperty(OTP);
            redactionActive = true;
        }
        try {
            EmailTestMailbox mailbox = EmailTestMailbox.create();
            System.setProperty(ADDRESS, mailbox.address());
            Set<String> previous = mailbox.messageIds();
            screen.enterEmail(mailbox.address());
            long sent = System.currentTimeMillis();
            screen.submit();
            screen.assertSingleOtp(mailbox.address());
            String code = mailbox.awaitCodeAfter(previous, sent);
            System.setProperty(OTP, code);
            screen.typeSecurityCode(code);
            screen.finishConfirmation();
            Assert.assertTrue("Email verification changed the new user's identity", uid.equals(currentProfile()));
            linkedProfile = uid;
            Allure.addAttachment("New-user email", "Mandatory form verified by OTP on the original profile");
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted during QA email verification", failure);
        } catch (RuntimeException failure) {
            throw failure;
        } catch (Exception failure) {
            throw new IllegalStateException("QA mailbox or code delivery failed", failure);
        }
    }

    boolean linkedDuringTest(String profile) {
        return linkedProfile != null && linkedProfile.equals(profile);
    }

    @Override protected void after() {
        if (!redactionActive) return;
        restore(ADDRESS, previousAddress);
        restore(OTP, previousOtp);
    }

    private static void restore(String key, String value) {
        if (value == null) System.clearProperty(key);
        else System.setProperty(key, value);
    }
}
