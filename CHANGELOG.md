# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project
adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Added

- Added APK/AAB size analyzer with category breakdown, DEX info, duplicates, comparison, and budget CLI.
- Initial project structure from the factory utility template.

### Fixed

- Folders nested inside assets, such as `assets/www/res/`, keep the category of their parent.
- `resources.pb` of an AAB counts as resources.
- Unknown budget keys and negative budgets are errors instead of being ignored.
- Directory entries are not reported as duplicates.
- DEX headers with an ID count above `Int.MAX_VALUE` are rejected.
