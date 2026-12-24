# QuranHub for Android

[![License Badge](https://img.shields.io/github/license/QuranHub/quranhub-android)](https://github.com/QuranHub/quranhub-android/blob/master/LICENSE)
[![Latest Release Badge](https://img.shields.io/github/v/release/QuranHub/quranhub-android)](https://github.com/QuranHub/quranhub-android/releases/latest)
[![PRs Welcome](https://img.shields.io/badge/PRs-welcome-brightgreen.svg?style=flat)](http://makeapullrequest.com)
[![Android CI](https://github.com/QuranHub/quranhub-android/actions/workflows/android.yml/badge.svg)](https://github.com/QuranHub/quranhub-android/actions/workflows/android.yml)

![QuranHub Banner Image](https://www.quranhub.app/image/quranhub_banner.png)

[QuranHub](https://www.quranhub.app) is a project that aims to be the single destination to read & study the Quran.

The QuranHub Android mobile app provides the following features:
- The Quran in both Hafs & Warsh recitations.
- Quran audio by various reciters.
- Customizable audio repeat.
- Quran tafsir (explanation) & translation in various languages.
- Ability to highlight verses (ayas) to show more options like playing their audio or showing their tafsir.
- Verse bookmarking, and sharing.
- Ability to add text & audio notes to verses.
- Advanced search in the Quran.
- Quran reader (mus'haf) night mode for easier reading of the Quran.
- Quran topics with their verses in the Quran.

Download the app from the Google Play Store:  
<a href="https://play.google.com/store/apps/details?id=app.quranhub">
  <img alt="Get it on Google Play"
       width="185"
       src="https://play.google.com/intl/en_us/badges/images/generic/en-play-badge.png" />
</a>

## What's New
See the project's *releases page* for a list of versions with their changelogs.

**[View Releases](https://github.com/QuranHub/quranhub-android/releases)**

If you watch this repository, GitHub will send you an email every time we publish an update.

## Contributing
When contributing to this repository, please first discuss the change you wish to make via issue, email, or any other method with the owners of this repository before making a change.

Please read [CONTRIBUTING.md](https://github.com/QuranHub/quranhub-android/blob/master/CONTRIBUTING.md) for our code of conduct and details on contributing to the project.

Also, refer to the repository's [project boards](https://github.com/QuranHub/quranhub-android/projects) where we organize and prioritize the work.

#### Steps for contributing to this repository:
1.  Fork it.
2.  Create your feature branch:  `git checkout -b my-new-feature`
3.  Commit your changes:  `git add .`  `git commit -m 'Add some feature'`
4.  Push to the branch:  `git push origin my-new-feature`
5.  Create a new Pull Request.

#### Code Style Guidelines
We follow the code style guidelines outlined in [Ribot's Project & Code Guidelines](https://github.com/ribot/android-guidelines/blob/master/project_and_code_guidelines.md).

#### Snapshot Tests
CI compares the app's screens with the golden images in `app/src/test/snapshots/`. If your change alters a screen, update them in one of two ways:
- Run `./gradlew recordPaparazziDebug` locally and commit the images of the screens you changed (they are stored with [Git LFS](https://git-lfs.com)).
- Comment `/rerecord-snapshots` on the pull request, and CI records the images on Linux, then commits to its branch every image that comes out different. This needs write access to this repository, and doesn't work on pull requests from forks.

#### Versioning
We use  [SemVer](http://semver.org/)  for versioning.

#### License
This project is licensed under the [GNU General Public License v3.0 (GPL-3.0)](https://www.gnu.org/licenses/gpl-3.0.en.html). See the [LICENSE](LICENSE) file for the full license text.

#### Documentation & Wiki
Info and documentation are available in this repository's [GitHub Wiki](https://github.com/QuranHub/quranhub-android/wiki). If you have any questions feel free to open a new issue on this repository.
