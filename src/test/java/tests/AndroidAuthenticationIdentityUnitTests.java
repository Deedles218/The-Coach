package tests;

import lib.AndroidModuleEvidence;
import org.junit.Assert;
import org.junit.Test;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

/** Reject stale, foreign-process and incomplete native identity evidence. */
public class AndroidAuthenticationIdentityUnitTests {
    private static final String A="qa_identity_A_1234567890";
    private static final String B="qa_identity_B_1234567890";
    private static final long BOUNDARY=1700000000000L;
    private String line(String time,String pid,String event) {
        return time+" "+pid+" 88 D FirebaseAuth: "+event+"\n";
    }
    private String pair(String time,String pid,String uid) {
        return line(time,pid,"Notifying id token listeners about user ( "+uid+" ).")
                +line(time,pid,"Notifying auth state listeners about user ( "+uid+" ).");
    }
    private String read(String records,long boundary) throws Exception {
        Method method=AndroidModuleEvidence.class.getDeclaredMethod("firebaseAuthIdentity",String.class,String.class,long.class);
        method.setAccessible(true);
        try {return (String)method.invoke(null,records,"42",boundary);}
        catch(InvocationTargetException e) {
            if(e.getCause() instanceof IllegalStateException)throw (IllegalStateException)e.getCause();
            if(e.getCause() instanceof IllegalArgumentException)throw (IllegalArgumentException)e.getCause();
            throw e;
        }
    }
    @Test public void aFreshConsistentSdkPairProvidesTheActualUid() throws Exception {
        Assert.assertEquals(A,read(pair("1700000000.500","42",A),BOUNDARY));
    }
    @Test(expected=IllegalStateException.class) public void previousAuthenticationCannotSatisfyTheBoundary() throws Exception {
        read(pair("1699999999.999","42",A),BOUNDARY);
    }
    @Test public void anotherProcessCannotOverrideTheSelectedAppsIdentity() throws Exception {
        Assert.assertEquals(A,read(pair("1700000000.500","42",A)+pair("1700000001.500","99",B),BOUNDARY));
    }
    @Test(expected=IllegalStateException.class) public void aTokenNotificationAloneDoesNotProveAuthState() throws Exception {
        read(line("1700000000.500","42","Notifying id token listeners about user ( "+A+" )."),BOUNDARY);
    }
    @Test(expected=IllegalStateException.class) public void anAuthStateNotificationAloneDoesNotProveTheTokenIdentity() throws Exception {
        read(line("1700000000.500","42","Notifying auth state listeners about user ( "+A+" )."),BOUNDARY);
    }
    @Test(expected=IllegalStateException.class) public void mismatchedLatestAuthAndTokenAreRejected() throws Exception {
        read(pair("1700000000.500","42",A)+line("1700000001.500","42","Notifying id token listeners about user ( "+B+" )."),BOUNDARY);
    }
    @Test public void aLaterCompletedLoginReplacesTheInitialAnonymousIdentity() throws Exception {
        Assert.assertEquals(B,read(pair("1700000000.500","42",A)+pair("1700000001.500","42",B),BOUNDARY));
    }
    @Test(expected=IllegalStateException.class) public void aLaterSignOutInvalidatesTheEarlierPair() throws Exception {
        read(pair("1700000000.500","42",A)+line("1700000001.500","42","Notifying auth state listeners about a sign-out event."),BOUNDARY);
    }
    @Test(expected=IllegalStateException.class) public void missingMalformedOrForeignEvidenceCannotFallBackToAnExpectedUid() throws Exception {
        read(pair("1700000000.500","99",A)+pair("1700000000.500","42","short")+"unstructured uid="+B,BOUNDARY);
    }
    @Test public void millisecondBoundaryIsPreserved() throws Exception {
        Assert.assertEquals(B,read(pair("1700000000.122","42",A)+pair("1700000000.123","42",B),BOUNDARY+123));
    }
}
