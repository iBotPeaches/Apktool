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
import brut.xml.XmlUtils;
import org.w3c.dom.Document;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;

import org.junit.*;
import static org.junit.Assert.*;

public class IncrementalBuildTest extends BaseTest {
    private Path mApkDir;

    @Before
    public void beforeTest() throws Exception {
        mApkDir = Files.createTempDirectory(sTmpDir, "incremental").resolve("orig");
        copyResourceDir(IncrementalBuildTest.class, "network_config/none", mApkDir);
        buildAndDecode();
    }

    @Test
    public void unchangedTest() throws Exception {
        Path manifest = mApkDir.resolve("build/apk/AndroidManifest.xml");
        FileTime time = FileTime.fromMillis((System.currentTimeMillis() / 1000 + 3600) * 1000);
        Files.setLastModifiedTime(manifest, time);

        buildAndDecode();
        assertEquals(time, Files.getLastModifiedTime(manifest));
    }

    @Test
    public void apkInfoChangeTest() throws Exception {
        Path apkInfoFile = mApkDir.resolve("apktool.yml");
        ApkInfo apkInfo = ApkInfo.load(apkInfoFile);
        apkInfo.getVersionInfo().setVersionCode(77);
        apkInfo.save(apkInfoFile);
        // Don't depend on the resolution of file timestamps.
        Files.setLastModifiedTime(apkInfoFile, FileTime.fromMillis(System.currentTimeMillis() + 2000));

        apkInfo = ApkInfo.load(buildAndDecode().resolve("apktool.yml"));
        assertEquals(77, apkInfo.getVersionInfo().getVersionCode());
    }

    @Test
    public void optionsChangeTest() throws Exception {
        sConfig.setDebuggable(true);
        assertEquals("true", buildAndReadAttribute("debuggable"));
        sConfig.setDebuggable(false);
        assertEquals("", buildAndReadAttribute("debuggable"));

        sConfig.setNetSecConf(true);
        assertEquals("@xml/network_security_config", buildAndReadAttribute("networkSecurityConfig"));
        sConfig.setNetSecConf(false);
        assertEquals("", buildAndReadAttribute("networkSecurityConfig"));
    }

    private Path buildAndDecode() throws Exception {
        Path testApk = mApkDir.resolveSibling("test.apk");
        new ApkBuilder(mApkDir, sConfig).build(testApk);

        Path outDir = Files.createTempDirectory(sTmpDir, "decoded").resolve("new");
        new ApkDecoder(testApk, sConfig).decode(outDir);
        return outDir;
    }

    private String buildAndReadAttribute(String name) throws Exception {
        Document doc = XmlUtils.loadDocument(buildAndDecode().resolve("AndroidManifest.xml"), true);
        return XmlUtils.evaluateXPath(doc, "/manifest/application/@android:" + name, String.class);
    }
}
