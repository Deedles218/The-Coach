package lib;

import lib.ui.CoachFlowPageObject;
import lib.ui.android.AndroidCoachFlowPageObject;
import lib.ui.ios.iOSCoachFlowPageObject;
import org.junit.Assert;

/** Reuses a prepared session, or restores the configured account through ordinary login. */
public final class PreparedMobileProfile {
    private PreparedMobileProfile() {}

    public static void assertPreservationAllowed() {
        Assert.assertEquals("Prepared profiles require logout isolation so the app is not reinstalled",
                "logout", TestData.testIsolationMode());
    }

    public static void verifyFromToday(CoachFlowPageObject coach) {
        String email = TestData.existingProgressAccountEmail();
        coach.ensureExistingProgressUserIsLoggedIn(email, TestData.existingProgressAccount().getOtp());
        coach.openToday();
        coach.openProfile();
        if (Platform.getInstance().isAndroid()) {
            try {
                ((AndroidCoachFlowPageObject) coach).assertAuthenticatedProfileForEmail(email);
            } finally {
                coach.returnToMainScreenFromProfile();
            }
        } else {
            try {
                ((iOSCoachFlowPageObject) coach).assertAuthenticatedProfileForEmail(email);
            } finally {
                coach.openToday();
            }
        }
    }
}
