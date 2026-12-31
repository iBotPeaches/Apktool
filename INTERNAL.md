# Releasing a new version.

The steps taken for slicing an official release of Apktool.

### Ensuring proper license headers

_Currently broken after movement to kotlin dsl._

### Tagging the release.

Inside `build.gradle.kts` there are two lines.

    version
    suffix

For a release, `version` must be the version being released and `suffix` must be empty (it reads
`SNAPSHOT` during development). The commit of the release should have 1 change only - the change above.

The release workflows are numbered: `1. Prepare Release`, `2. Release` and `3. Post Release` are used in
that order, while `4. Release Docs` runs on its own when the GitHub release is published.

Run the [Prepare Release workflow](https://github.com/iBotPeaches/Apktool/actions/workflows/1_prepare_release.yml)
from `main` (or a maintenance branch) and pick `patch`, `minor` or `major`. It takes the last tag reachable
from that branch, increments it, and opens a PR titled `build: version x.x.x tagged` from `release/vx.x.x`
with that one change. CI is started on the branch by the workflow.

    gh workflow run 1_prepare_release.yml -f bump=patch

Merge the PR, then pull the branch so the merge commit is checked out.

At this point we now have the commit of the release, but we need to tag it using the following message.

    git tag -a vx.x.x -m "changed version to vx.x.x" -s

For example for the `2.2.1` release.

    git tag -a v2.2.1 -m "changed version to v2.2.1" -s

### Pushing the release.

Releases are built by GitHub Actions, not on a local machine. Pushing the tag is what kicks it off.

    git push origin main
    git push origin vx.x.x

    git push bitbucket main
    git push bitbucket vx.x.x

The [Release workflow](.github/workflows/2_release.yml) then runs against the tag and will:

1. Build and test with `./gradlew build shadowJar proguard release` (JDK 17, no build cache).
2. Fail if the built jar is not `apktool_x.x.x.jar` - ie the tag does not match `version` or `suffix` was not emptied.
3. Upload the Maven artifacts to the Central Portal (signed, but **not** released).
4. Generate an [artifact attestation](https://docs.github.com/en/actions/security-for-github-actions/using-artifact-attestations)
   for `apktool_x.x.x.jar` and the library jars.
5. Create a **draft** GitHub release named `Apktool vx.x.x` with the jar, a `.sha256` file and generated notes.

The md5/sha256 hashes are printed in the summary of the workflow run. These are our main hashes. All others
(Bitbucket, Backup) must match these. If they do not - they are invalid.

#### One-time setup

The workflow runs in the `release` environment, which only allows `v*` tags. It needs these environment secrets:

| Secret | Value |
| --- | --- |
| `MAVEN_CENTRAL_USERNAME` | Token username from https://central.sonatype.com/usertoken |
| `MAVEN_CENTRAL_PASSWORD` | Token password from https://central.sonatype.com/usertoken |
| `SIGNING_KEY` | `gpg --export-secret-keys --armor {gpgKeyId}` |
| `SIGNING_KEY_PASSWORD` | Passphrase of the above key |

If `MAVEN_CENTRAL_USERNAME` is missing the Maven step is skipped with a warning and the rest still runs.

#### Releasing locally (fallback)

> [!IMPORTANT]
> Building Apktool (and publishing Maven artifacts) requires JDK 17+.

If Actions is unavailable, the same build can be made locally from a clean checkout of the tag.

    ./gradlew clean
    ./gradlew build shadowJar proguard release

For Maven you need a `gradle.properties` file in root with the structure below, then run
`./gradlew release publishToMavenCentral`.

```
signing.keyId={gpgKeyId}
signing.password={gpgPassphrase}
signing.secretKeyRingFile={gpgSecretKeyRingLocation}

mavenCentralUsername={sonatypeUsername}
mavenCentralPassword={sonatypePassword}
```

* Generate secret key ring - `gpg --export-secret-keys -o ~/.gnupg/secring.gpg`

### Testing the binary.

Download the jar from the draft release (or the workflow run) and confirm it came from our workflow.

    gh release download vx.x.x --repo iBotPeaches/Apktool
    gh attestation verify apktool_x.x.x.jar --repo iBotPeaches/Apktool
    sha256sum -c apktool_x.x.x.jar.sha256

Run this version against some of the fixed bugs in this release. This is a simple test to ensure the build
had no errors.

The build is reproducible, so building the tag locally with the same JDK should give the exact same sha256.

### Lets get uploading.

The binary ends up in 4 places. Always upload the jar downloaded above - never a locally built one.

1. [Github Releases](https://github.com/iBotPeaches/Apktool/releases) - Since `2.2.1`.
2. [Bitbucket Downloads](https://bitbucket.org/iBotPeaches/apktool/downloads)
3. [Backup Mirror](https://connortumbleson.com/apktool/)
4. [Maven Central](https://central.sonatype.com/namespace/org.apktool)

#### GitHub

The workflow already made a draft release with the jar attached. Head to [releases](https://github.com/iBotPeaches/Apktool/releases),
review the generated notes and publish it. Releases are immutable once published, so check the assets first.
We link the release blog post in the description, so either wait for the post or leave it out.

#### Bitbucket

Head to the URL attached to the hyperlink #2 above. There will be a "Add Files"
button on the top right of the page. Upload the `apktool_x.x.x.jar` file.

After it is uploaded. Immediately visit the page and download it. Check the `sha256` for a match.

#### Backup Server

Access to this server is probably limited so this option may not be possible. SSH into the
`connortumbleson.com` server with username `connor`. Head to `public_html/apktool` and upload
the `apktool_x.x.x.jar` to it.

Now re-generate the md5/sha256 hashes for these files.

    md5sum *.jar > md5.md5sum
    sha256sum *.jar > sha256.shasum

Check the `md5.md5sum` file for the hashes. The file will look something like this.

    6de3e097943c553da5db2e604bced332  apktool_1.4.10.jar
    ...
    1e6be08d3f9bb4b442bb85cf4e21f1c1  apktool_2.2.2.jar

Additionally check the `sha256.shasum` file for the hashes. This file will look almost identical to the above
except for containing sha256 hashes.

The hashes match so we are good with the backup server.

#### Maven Central

The workflow only uploads the deployment. Log in to the [Central Portal](https://central.sonatype.com/publishing/deployments)
and confirm you see the recently made deployment. You'll want to:

 * Wait for it to be validated
 * Publish it (or drop it if something is wrong)
 * Wait 20min - 2 hours for it to appear [here](https://mvnrepository.com/artifact/org.apktool/apktool-lib)

### Starting the next dev cycle.

Once the tag is pushed, run the [Post Release workflow](https://github.com/iBotPeaches/Apktool/actions/workflows/3_post_release.yml)
from the same branch and pick how to increment the just released version (`minor` by default). It opens a PR
titled `build: start new dev cycle (x.x.x-SNAPSHOT)` that bumps `version` and sets `suffix` back to `SNAPSHOT`.

    gh workflow run 3_post_release.yml -f bump=minor

It refuses to run if `suffix` is not empty or the `vx.x.x` tag is missing. The version it sets is only the
planned one - the real release version is always picked in the Prepare Release workflow.

With those done, time to get writing the release post.

We currently blog the releases on the [Connor Tumbleson personal blog](https://connortumbleson.com/).
This may change and the formatting of these release posts change over time.

Some recent releases for understanding the pattern can be found below.

1. [2.2.1](https://connortumbleson.com/2016/10/18/apktool-v2-2-1-released/)
2. [2.2.0](https://connortumbleson.com/2016/08/07/apktool-v2-2-0-released/)
3. [2.0.2](https://connortumbleson.com/2015/10/12/apktool-v2-0-2-released/)
4. [2.0.0](https://connortumbleson.com/2015/04/20/apktool-v2-0-0-released/)

For obtaining commit authors and counts. The following command does the legwork:

    git shortlog -s -n --all --no-merges --since="05 Sept 2018"

Obviously replacing the date with the release date of the last version.

So write the post. I tend to always include the following:

1. Image of release for featured image when reshared on socials.
2. Quick sentence or two for SEO to describe the meat of this release.
3. Commit count and total for this release with author names.
4. Changelog linking to the bugs that were fixed.
5. Download including the md5/sha256 hash.
6. Link dump to Project Site, GitHub, Bug Tracker and XDA Thread.

Now that you've written this post. We need to go post it in places and update places where
Apktool is released.

### XDA Thread

We have a [thread](https://forum.xda-developers.com/showthread.php?t=1755243) on XDA Developers.
This thread follows the same pattern for all releases.

When writing a response to the XDA thread we follow another pattern of release notes. These examples
can be found below:

1. [2.2.2](https://forum.xda-developers.com/showpost.php?p=70687935&postcount=4635)
2. [2.2.1](http://forum.xda-developers.com/showpost.php?p=69188139&postcount=4478)
3. [2.0.0](http://forum.xda-developers.com/showpost.php?p=60255972&postcount=3063)

### Apktool Website

Publishing the GitHub release starts the `4. Release Docs` workflow, which triggers the
[Release Post workflow](https://github.com/iBotPeaches/apktool.org/actions/workflows/release.yml) in the `apktool.org` repo.
If it did not run, start it by hand. It defaults to the latest release.

    gh workflow run release.yml --repo iBotPeaches/apktool.org

The trigger uses a GitHub App that is installed on `apktool.org` only, with the single repository permission
`Actions: read and write`. There is no private key involved - the app has a workload federation policy that
trusts `.github/workflows/4_release_docs.yml` of this repo, so the workflow authenticates with its OIDC token.
The only configuration is the `DOCS_APP_CLIENT_ID` variable (client ID of the app) in the `release` environment.

It downloads the released jar, checks it against the release digest and opens a draft PR that:

1. Migrates `unreleased.mdx` to a new blog post, with the md5/sha256 hashes filled in.
2. Updates the homepage intro.
3. Updates the download link in header.

The PR lists the commit count and authors since the last release. What is left is writing the summary
at the top of the post and uploading the jar to Bitbucket before merging, as the download links point there.

### Update Milestones

Now that we've released a version, we should hopefully have no more tickets in the release just published.
If there are, move those tickets to the next milestone.

You can head to [milestones](https://github.com/iBotPeaches/Apktool/milestones) to close the just
released version and create another.

I tend to create the next release (In this case `2.2.3`) with an ETA of 3 months in the future. This
is just a guideline but helps me to release a new version every 3 months.

### Social Spam

The final step is to send this release into the wild via some social posting. Head to the blog
where the release post was and send that link to Twitter, Google and whatever else you use.

Relax and watch the bug tracker.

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
