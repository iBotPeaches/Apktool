# Releasing a new version.

Releases are built and published by GitHub Actions, never from a local machine. The workflows are numbered
in the order they are used.

| Step | Who | What |
| --- | --- | --- |
| 1 | You | Run `1. Prepare Release` and merge its PR |
| 2 | You | Tag the merge commit and push the tag |
| 3 | Actions | `2. Release` builds, attests, uploads to Maven Central and drafts the GitHub release |
| 4 | You | Verify the jar, publish the Maven deployment and the GitHub release |
| 5 | Actions | `3. Release Docs` opens the release post PR in `apktool.org` |
| 6 | You | Run `4. Post Release` and merge its PR |
| 7 | You | Finish the post, mirrors, milestones and announcements |

### 1. Prepare the release.

Run the [Prepare Release workflow](https://github.com/iBotPeaches/Apktool/actions/workflows/1_prepare_release.yml)
from `main` (or a maintenance branch) and pick `patch`, `minor` or `major`.

    gh workflow run 1_prepare_release.yml -f bump=patch

It takes the last tag reachable from that branch, increments it, and opens a PR titled
`build: version x.x.x tagged` from `release/vx.x.x`. The PR has 1 change only - in `build.gradle.kts`
it sets `version` to the release and empties `suffix` (which reads `SNAPSHOT` during development).

CI is started on the branch by the workflow. Merge the PR once it is green.

### 2. Tag the release.

This is the only step done locally, as the tag is signed and only admins may create `v*` tags.

    git checkout main && git pull
    git tag -a vx.x.x -m "changed version to vx.x.x" -s
    git push origin vx.x.x

Mirror it to Bitbucket as well.

    git push bitbucket main
    git push bitbucket vx.x.x

### 3. The release build.

Pushing the tag starts the [Release workflow](https://github.com/iBotPeaches/Apktool/actions/workflows/2_release.yml), which will:

1. Build and test with `./gradlew build shadowJar proguard release` (JDK 17, no build cache).
2. Fail if the built jar is not `apktool_x.x.x.jar` - ie the tag does not match `version` or `suffix` was not emptied.
3. Upload the Maven artifacts to the Central Portal (signed, but **not** released).
4. Generate an [artifact attestation](https://docs.github.com/en/actions/security-for-github-actions/using-artifact-attestations)
   for `apktool_x.x.x.jar` and the library jars.
5. Create a **draft** GitHub release named `Apktool vx.x.x` with the jar, a `.sha256` file and generated notes.

The md5/sha256 hashes are printed in the summary of the workflow run. These are our main hashes. All others
(Bitbucket, Backup) must match these. If they do not - they are invalid.

### 4. Verify and publish.

Download the jar from the draft release and confirm it came from our workflow.

    gh release download vx.x.x --repo iBotPeaches/Apktool
    gh attestation verify apktool_x.x.x.jar --repo iBotPeaches/Apktool
    sha256sum -c apktool_x.x.x.jar.sha256

Run this version against some of the fixed bugs in this release. This is a simple test to ensure the build
had no errors. Neither of the next two can be undone, so do this first.

**Maven Central** - Log in to the [Central Portal](https://central.sonatype.com/publishing/deployments) and find
the deployment the workflow uploaded.

 * Wait for it to be validated
 * Publish it (or drop it if something is wrong)
 * Wait 20min - 2 hours for it to appear [here](https://mvnrepository.com/artifact/org.apktool/apktool-lib)

**GitHub** - Head to [releases](https://github.com/iBotPeaches/Apktool/releases), review the generated notes of the
draft and publish it. Releases are immutable once published, so check the assets first.

### 5. The release post.

Publishing the GitHub release starts the `3. Release Docs` workflow, which triggers the
[Release Post workflow](https://github.com/iBotPeaches/apktool.org/actions/workflows/release.yml) in the `apktool.org` repo.
If it did not run, start it by hand. It defaults to the latest release.

    gh workflow run release.yml --repo iBotPeaches/apktool.org

It downloads the released jar, checks it against the release digest and opens a draft PR that:

1. Migrates `unreleased.mdx` to a new blog post, with the md5/sha256 hashes filled in.
2. Updates the homepage intro.
3. Updates the download link in header.

The PR lists the commit count and authors since the last release. What is left is writing the summary
at the top of the post. Do not merge it until the jar is on Bitbucket, as the download links point there.

### 6. Start the next dev cycle.

Run the [Post Release workflow](https://github.com/iBotPeaches/Apktool/actions/workflows/4_post_release.yml)
from the same branch and pick how to increment the just released version (`minor` by default).

    gh workflow run 4_post_release.yml -f bump=minor

It opens a PR titled `build: start new dev cycle (x.x.x-SNAPSHOT)` that bumps `version` and sets `suffix` back
to `SNAPSHOT`. It refuses to run if `suffix` is not empty or the `vx.x.x` tag is missing. The version it sets is
only the planned one - the real release version is always picked in the Prepare Release workflow.

### 7. Everything else.

Always use the jar downloaded from the GitHub release - never a locally built one.

#### Bitbucket

Head to [Bitbucket Downloads](https://bitbucket.org/iBotPeaches/apktool/downloads). There will be a "Add Files"
button on the top right of the page. Upload the `apktool_x.x.x.jar` file.

After it is uploaded. Immediately visit the page and download it. Check the `sha256` for a match.
Now the release post PR can be merged.

#### Backup Server

Access to this server is probably limited so this option may not be possible. SSH into the
`connortumbleson.com` server with username `connor`. Head to `public_html/apktool` and upload
the `apktool_x.x.x.jar` to it.

Now re-generate the md5/sha256 hashes for these files.

    md5sum *.jar > md5.md5sum
    sha256sum *.jar > sha256.shasum

Check that the new entry in both files matches the hashes of the workflow run.

#### Milestones

Now that we've released a version, we should hopefully have no more tickets in the release just published.
If there are, move those tickets to the next milestone.

You can head to [milestones](https://github.com/iBotPeaches/Apktool/milestones) to close the just
released version and create another, with an ETA of 3 months in the future. This is just a guideline
but helps to release a new version every 3 months.

#### Announcements

Link the release post in the description of the GitHub release (the notes stay editable), then post it
to the [XDA thread](https://forum.xda-developers.com/showthread.php?t=1755243) and whatever socials you use.

Relax and watch the bug tracker.

### Configuration

Both tag-triggered workflows run in the `release` environment, which only allows `v*` tags.

| Name | Type | Value |
| --- | --- | --- |
| `MAVEN_CENTRAL_USERNAME` | Secret | Token username from https://central.sonatype.com/usertoken |
| `MAVEN_CENTRAL_PASSWORD` | Secret | Token password from https://central.sonatype.com/usertoken |
| `SIGNING_KEY` | Secret | `gpg --export-secret-keys --armor {gpgKeyId}`, public key must be on a keyserver |
| `SIGNING_KEY_PASSWORD` | Secret | Passphrase of the above key |
| `DOCS_APP_CLIENT_ID` | Variable | Client ID of the GitHub App that triggers the release post |
| `DOCS_APP_PRIVATE_KEY` | Secret | Private key (`.pem`) generated for that app |

If `MAVEN_CENTRAL_USERNAME` is missing the Maven step is skipped with a warning and the rest still runs.
The same goes for `DOCS_APP_CLIENT_ID` and the release post.

The GitHub App is installed on `apktool.org` only, with the single repository permission
`Actions: read and write`. The workflow exchanges its private key for a token that lasts an hour. Workload
federation (OIDC) would remove the key, but it only supports apps owned by an organization.

# Building aapt2 binaries.

The steps taken for building our modified aapt2 binaries for apktool.

### Getting the modified `frameworks/base` repo.
First step is using the [platform_frameworks_base](https://github.com/iBotPeaches/platform_frameworks_base) repo.

While previously unorganized, the repo now follows the branch naming convention depending on the current Android version.
So `apktool_7.1` corresponds to the 7.1 Android release. This branch should work for all `android-7.1.x` tags for AOSP.

We didn't follow this naming convention until Android 7.1. So don't go looking for older versions. We also didn't keep it for long,
so `apktool_14.0.0` was the last one to refer based on Android release. Versions generally are now `apktool-x.y.z` corresponding
to the version of Apktool that iteration is intended for.

This repo has a variety of changes applied. These changes range from disabling optimizations to lessening the rules
that aapt2 regularly has. We do this because apktool's job is to not fix apks, but rather keep them as close to the
original as they were.

### First we need the AOSP source

As cheesy as it is, just follow this [downloading](https://source.android.com/source/downloading.html) link in order
to get the source downloaded. This is no small download, expect to use 150-250GB.

Some optimization techniques for a smaller clone:

 * `~/bin/repo init -u https://android.googlesource.com/platform/manifest -b android16-release --partial-clone` - Partial clone
 * `repo sync -c` - Only current branch

After that, you need to build AOSP via this [documentation](https://source.android.com/source/building.html) guide. Now
we aren't building the entire AOSP package, the initial build is to just see if you are capable of building it.

We check out a certain tag or branch. Currently, we use

 * aapt2 - `android-17-release`

### Including our modified `frameworks/base` package.

There is probably a more automated way to do this, but for now:

1. `cd frameworks/base`
2. `git remote add origin git@github.com:iBotPeaches/platform_frameworks_base.git`
3. `git fetch origin -v`
4. `git checkout origin/apktool-{x}`

#### Mac Patch

Normally you'll be building this on a recent macOS that isn't supported. You'll want to follow these steps:

1. `vim build/soong/cc/config/darwin_host.go`
2. Find `darwinSupportedSdkVersions` array.
3. Add number that corresponds to output of: `find /Applications/Xcode.app/Contents/Developer/Platforms/MacOSX.platform/Developer/SDKs -iname "*.sdk"`

### Building the aapt2 binary.

The steps below are different per flavor and operating system.

#### Linux / Windows
1. `source build/envsetup.sh`
1. `lunch aosp_cf_x86_64_only_phone-aosp_current-eng`
1. `m aapt2`
1. `strip out/host/linux-x86/bin/aapt2`
1. `strip out/host/linux-x86/bin/aapt2_64`
1. `strip out/host/windows-x86/bin/aapt2.exe`
1. `strip out/host/windows-x86/bin/aapt2_64.exe`

#### Mac
1. `export ANDROID_JAVA_HOME=/Path/To/Jdk`
1. `source build/envsetup.sh`
1. `lunch aosp_cf_x86_64_only_phone-aosp_current-eng`
1. `m aapt2`
1. `strip out/host/darwin-x86/bin/aapt2_64`

#### Confirming aapt2 builds are static

There are some issues with some dependencies (namely `libc++`) in which they are built in the shared state. This is
alright in the scope and context of AOSP/Android Studio, but once you leave those two behind and start using aapt2 on
its own, you encounter some issues. The key is to force `libc++` to be built statically which takes some tweaks with the
AOSP build systems as that dependency isn't standard like `libz` and others.

You can test the finalized project using tools like `ldd` (unix) and `otool -L` (mac) for testing the binaries looking
for shared dependencies.

# Gradle Tips n Tricks

    ./gradlew build shadowJar proguard -x test

This skips the testing suite (which currently takes 2-4 minutes). Use this when making quick builds and save the testing
suite before pushing to GitHub.

    ./gradlew test --debug-jvm

This enables debugging on the test suite. This starts the debugger on port 5005 which you can connect with IntelliJ.

    ./gradlew :brut.apktool:apktool-lib:test ---tests "*BuildAndDecodeTest"

This runs the library project of Apktool, selecting a specific test to run. Comes in handy when writing a new test and
only wanting to run that one. The asterisk is used to the full path to the test can be ignored. You can additionally
match this with the debugging parameter to debug a specific test. This command can be found below.

    ./gradlew :brut.apktool:apktool-lib:test --tests "*BuildAndDecodeTest" --debug-jvm
