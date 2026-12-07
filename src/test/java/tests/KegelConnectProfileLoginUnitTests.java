package tests;

import lib.ui.CoachFlowPageObject;
import lib.ui.KegelCasePageObject;
import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.remote.RemoteWebDriver;
import org.openqa.selenium.remote.RemoteWebElement;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;

public class KegelConnectProfileLoginUnitTests {
    private String previousPlatform;
    private String previousFixture;
    private Path fixture;

    @Before public void prepare() throws Exception {
        previousPlatform = System.getProperty("platform");
        previousFixture = System.getProperty("coach.kegelUi.fixture");
        fixture = Files.createTempFile("coach-connect-profile-", ".properties");
        configure("ios", "quiz-profile");
    }

    @After public void restore() throws Exception {
        if (previousPlatform == null) System.clearProperty("platform");
        else System.setProperty("platform", previousPlatform);
        if (previousFixture == null) System.clearProperty("coach.kegelUi.fixture");
        else System.setProperty("coach.kegelUi.fixture", previousFixture);
        if (fixture != null) Files.deleteIfExists(fixture);
    }

    private void configure(String platform, String flow) throws Exception {
        Files.write(fixture, ("platform=" + platform + "\napp.version=reviewed\nenvironment=prod\nauth.flow=" + flow
                + "\nauth.quiz=id:QUIZ\nauth.confirm=id:CONFIRM\nauth.changeEmail=id:CHANGE EMAIL"
                + "\nauth.emailForm=id:MAIL\nauth.existingLogin=id:LOGIN\nauth.profileReady=id:READY"
                + "\nauth.goal=Cultivate desire\n").getBytes(StandardCharsets.UTF_8));
        System.setProperty("platform", platform);
        System.setProperty("coach.kegelUi.fixture", fixture.toString());
    }

    private static final class ConnectOpened extends RuntimeException { }
    private static final class ConfirmOpened extends RuntimeException { }

    private static final class ProfileDriver extends RemoteWebDriver {
        boolean profile = true;
        boolean connect = true;
        boolean confirm;
        int connectLookups;
        int connectClicks;
        int confirmClicks;

        @Override public List<WebElement> findElements(By by) {
            String locator = by.toString();
            if ("By.id: CONNECT".equals(locator)) connectLookups++;
            boolean present = (profile && locator.contains("UserProfileView"))
                    || (connect && "By.id: CONNECT".equals(locator))
                    || (confirm && "By.id: CONFIRM".equals(locator))
                    || (profile && "By.id: READY".equals(locator));
            if (!present) return Collections.emptyList();
            return Collections.singletonList(new RemoteWebElement() {
                @Override public boolean isDisplayed() { return true; }
                @Override public boolean isEnabled() { return true; }
                @Override public String getAttribute(String key) { return "true"; }
                @Override public void click() {
                    if ("By.id: CONNECT".equals(locator)) { connectClicks++; throw new ConnectOpened(); }
                    if ("By.id: CONFIRM".equals(locator)) { confirmClicks++; throw new ConfirmOpened(); }
                    throw new AssertionError("Unexpected profile control: " + locator);
                }
            });
        }

        @Override public WebElement findElement(By by) {
            List<WebElement> rows = findElements(by);
            if (rows.isEmpty()) throw new org.openqa.selenium.NoSuchElementException(by.toString());
            return rows.get(0);
        }
    }

    private static final class Coach extends CoachFlowPageObject {
        int logoutPreparations;
        int welcomeLogins;
        int ordinaryLogins;
        Coach() { super(null); }
        @Override public void ensureLoggedOutOnStartScreen() { logoutPreparations++; }
        @Override public void loginWithEmailAndOtp(String email, String otp) { welcomeLogins++; }
        @Override public void ensureExistingProgressUserIsLoggedIn(String email, String otp) { ordinaryLogins++; }
    }

    private void login(ProfileDriver driver, Coach coach) throws Exception {
        new KegelCasePageObject(driver).loginExistingAccount(coach, "qa@example.invalid", "0000");
    }

    @Test public void iosAnonymousConnectProfileIsUsedWithoutDiscardingIt() throws Exception {
        ProfileDriver driver = new ProfileDriver(); Coach coach = new Coach();
        try { login(driver, coach); Assert.fail("The existing CONNECT helper was not used"); }
        catch (ConnectOpened expected) { }
        Assert.assertEquals(1, driver.connectClicks);
        Assert.assertEquals(0, coach.logoutPreparations);
        Assert.assertEquals(0, coach.welcomeLogins);
    }

    @Test public void legacyConfirmProfileRetainsItsExistingEntry() throws Exception {
        ProfileDriver driver = new ProfileDriver(); driver.connect = false; driver.confirm = true;
        Coach coach = new Coach();
        try { login(driver, coach); Assert.fail("The legacy CONFIRM entry was not used"); }
        catch (ConfirmOpened expected) { }
        Assert.assertEquals(1, driver.confirmClicks);
        Assert.assertEquals(0, coach.logoutPreparations);
    }

    @Test public void registeredProfileRetainsWelcomeLoginPreparation() throws Exception {
        ProfileDriver driver = new ProfileDriver(); driver.connect = false;
        Coach coach = new Coach(); login(driver, coach);
        Assert.assertEquals(1, coach.logoutPreparations);
        Assert.assertEquals(1, coach.welcomeLogins);
        Assert.assertEquals(0, driver.connectClicks);
    }

    @Test public void aStandaloneConnectButtonCannotMasqueradeAsTheAnonymousProfile() throws Exception {
        ProfileDriver driver = new ProfileDriver(); driver.profile = false;
        Coach coach = new Coach(); login(driver, coach);
        Assert.assertEquals(0, driver.connectClicks);
        Assert.assertEquals(1, coach.welcomeLogins);
    }

    @Test public void iosOrdinaryWelcomeFixtureKeepsItsOwnLoginContract() throws Exception {
        configure("ios", "welcome");
        ProfileDriver driver = new ProfileDriver(); Coach coach = new Coach(); login(driver, coach);
        Assert.assertEquals(1, coach.ordinaryLogins);
        Assert.assertEquals(0, driver.connectLookups);
    }

    @Test public void androidOrdinaryFixtureDoesNotEnterTheIosConnectHelper() throws Exception {
        configure("android", "welcome");
        ProfileDriver driver = new ProfileDriver(); Coach coach = new Coach(); login(driver, coach);
        Assert.assertEquals(1, coach.ordinaryLogins);
        Assert.assertEquals(0, driver.connectLookups);
    }

    @Test public void androidQuizFixtureRetainsItsExistingWelcomeFallback() throws Exception {
        configure("android", "quiz-profile");
        ProfileDriver driver = new ProfileDriver(); Coach coach = new Coach(); login(driver, coach);
        Assert.assertEquals(1, coach.welcomeLogins);
        Assert.assertEquals(0, driver.connectLookups);
    }
}
