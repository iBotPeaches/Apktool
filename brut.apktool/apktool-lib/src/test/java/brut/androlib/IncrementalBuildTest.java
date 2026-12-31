/*
 *  Copyright (C) 2010 Ryszard Wiśniewski <brut.alll@gmail.com>
 *  Copyright (C) 2010 Connor Tumbleson <connor.tumbleson@gmail.com>
 *
 *  Licensed under the Apache License, Version 2.0 (the "License");
 *  you may not use this file except in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *       https://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 */
package brut.androlib;

import brut.androlib.meta.ApkInfo;
import brut.util.IOUtils;
import brut.xml.XmlUtils;
import org.w3c.dom.Document;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;

import org.junit.*;
import static org.junit.Assert.*;

public class IncrementalBuildTest extends BaseTest {
    private static final String DEBUGGABLE = "/manifest/application/@android:debuggable";
    private static final String NET_SEC_CONF = "/manifest/application/@android:networkSecurityConfig";

    private Path mApkDir;
    private Path mTestApk;
    private int mDecodeCount;

    @Before
    public void beforeTest() throws Exception {
        Path testDir = Files.createTempDirectory(sTmpDir, "incremental");
        mApkDir = testDir.resolve("orig");
        mTestApk = testDir.resolve("test.apk");
        copyResourceDir(IncrementalBuildTest.class, "network_config/none", mApkDir);
    }

    @Test
    public void unchangedBuildIsSkippedTest() throws Exception {
        sConfig.setDebuggable(true);
        build();
        FileTime time = markManifest();

        build();
        assertEquals(time, Files.getLastModifiedTime(builtManifest()));
    }

    @Test
    public void versionInfoChangeTest() throws Exception {
        build();
        changeVersionInfo();
        build();
        assertVersionInfoChanged();
    }

    @Test
    public void versionInfoChangeManifestOnlyTest() throws Exception {
        IOUtils.deleteDirectory(mApkDir.resolve("res"));
        build();
        FileTime time = markManifest();

        build();
        assertEquals(time, Files.getLastModifiedTime(builtManifest()));

        changeVersionInfo();
        build();
        assertVersionInfoChanged();
    }

    @Test
    public void resourcesPackageNameChangeTest() throws Exception {
        build();

        // This is passed to aapt2 directly and is not part of the manifest.
        Path apkInfoFile = mApkDir.resolve("apktool.yml");
        ApkInfo apkInfo = ApkInfo.load(apkInfoFile);
        apkInfo.getResourcesInfo().setPackageName("brut.apktool.renamed");
        apkInfo.save(apkInfoFile);
        setNewerThanBuild(apkInfoFile);

        build();
        apkInfo = ApkInfo.load(decode().resolve("apktool.yml"));
        assertEquals("brut.apktool.renamed", apkInfo.getResourcesInfo().getPackageName());
    }

    @Test
    public void debuggableChangeTest() throws Exception {
        build();
        assertEquals("", evaluateManifest(DEBUGGABLE));

        sConfig.setDebuggable(true);
        build();
        assertEquals("true", evaluateManifest(DEBUGGABLE));

        sConfig.setDebuggable(false);
        build();
        assertEquals("", evaluateManifest(DEBUGGABLE));
    }

    @Test
    public void netSecConfChangeTest() throws Exception {
        build();
        assertEquals("", evaluateManifest(NET_SEC_CONF));

        sConfig.setNetSecConf(true);
        build();
        assertEquals("@xml/network_security_config", evaluateManifest(NET_SEC_CONF));

        sConfig.setNetSecConf(false);
        build();
        assertEquals("", evaluateManifest(NET_SEC_CONF));
    }

    private void build() throws Exception {
        new ApkBuilder(mApkDir, sConfig).build(mTestApk);
    }

    private Path decode() throws Exception {
        Path outDir = mApkDir.resolveSibling("new" + mDecodeCount++);
        new ApkDecoder(mTestApk, sConfig).decode(outDir);
        return outDir;
    }

    private String evaluateManifest(String expression) throws Exception {
        Document doc = XmlUtils.loadDocument(decode().resolve("AndroidManifest.xml"), true);
        return XmlUtils.evaluateXPath(doc, expression, String.class);
    }

    private void changeVersionInfo() throws Exception {
        Path apkInfoFile = mApkDir.resolve("apktool.yml");
        ApkInfo apkInfo = ApkInfo.load(apkInfoFile);
        apkInfo.getVersionInfo().setVersionCode(77);
        apkInfo.getVersionInfo().setVersionName("9.9");
        apkInfo.save(apkInfoFile);
        setNewerThanBuild(apkInfoFile);
    }

    private void assertVersionInfoChanged() throws Exception {
        ApkInfo apkInfo = ApkInfo.load(decode().resolve("apktool.yml"));
        assertEquals(77, apkInfo.getVersionInfo().getVersionCode());
        assertEquals("9.9", apkInfo.getVersionInfo().getVersionName());
    }

    private Path builtManifest() {
        return mApkDir.resolve("build/apk/AndroidManifest.xml");
    }

    private FileTime markManifest() throws Exception {
        // A rebuild would replace this with the current time.
        FileTime time = FileTime.fromMillis((System.currentTimeMillis() / 1000 + 3600) * 1000);
        Files.setLastModifiedTime(builtManifest(), time);
        return time;
    }

    private void setNewerThanBuild(Path file) throws Exception {
        // Don't depend on the resolution of file timestamps.
        long builtTime = Files.getLastModifiedTime(builtManifest()).toMillis();
        Files.setLastModifiedTime(file, FileTime.fromMillis(builtTime + 2000));
    }
}
