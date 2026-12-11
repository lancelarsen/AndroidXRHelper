package com.lancelarsen.xrhelper;
import org.junit.Test;
import static org.junit.Assert.*;
public class AppCatalogTest {
    @Test public void absentInstallerIsUnknownNotProofOfSideload(){assertEquals("Unknown",AppCatalog.sourceLabel(null,0));}
    @Test public void playStoreIsIdentified(){assertEquals("Google Play",AppCatalog.sourceLabel("com.android.vending",0));}
    @Test public void shellInstallerIsAdb(){assertEquals("ADB",AppCatalog.sourceLabel("com.android.shell",0));}
    @Test public void likelyBuilds(){
        for(String source:new String[]{"Unknown","ADB","Sideloaded"}) assertTrue(AppCatalog.likelySideload(0,source));
        for(String source:new String[]{"Store","Google Play","other.store"}) assertFalse(AppCatalog.likelySideload(0,source));
        for(int flags:new int[]{1,128,256}) assertFalse(AppCatalog.likelySideload(flags,"Unknown"));
    }
}
