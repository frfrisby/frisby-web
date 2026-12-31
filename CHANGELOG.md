# Changelog

## [1.10.0](https://github.com/frfrisby/frisby-web/compare/v1.9.1...v1.10.0) (2026-12-31)


### Features

* Add client-test-support module for unit testing Client. ([#111](https://github.com/frfrisby/frisby-web/issues/111)) ([5379a92](https://github.com/frfrisby/frisby-web/commit/5379a9255d13504c3f536f30cf6d2e03b1fed917))

## [1.9.1](https://github.com/frfrisby/frisby-web/compare/v1.9.0...v1.9.1) (2026-12-31)


### Documentation

* **client:** Document thrown/completed-exceptionally exceptions on *Spec send/stream methods. ([#107](https://github.com/frfrisby/frisby-web/issues/107)) ([4d8e367](https://github.com/frfrisby/frisby-web/commit/4d8e367657dd7e98720aa2f97cf465c323e58900))
* **pom:** Explain why byte-buddy-agent.version must track mockito-junit-jupiter. ([#109](https://github.com/frfrisby/frisby-web/issues/109)) ([c6849be](https://github.com/frfrisby/frisby-web/commit/c6849be64c30c179c84a3ca9ef14b55190ad6365))

## [1.9.0](https://github.com/frfrisby/frisby-web/compare/v1.8.0...v1.9.0) (2026-12-22)


### Features

* **client:** Add tag(String, String) for low-cardinality metric labels across all verb specs. ([#104](https://github.com/frfrisby/frisby-web/issues/104)) ([0ab67fc](https://github.com/frfrisby/frisby-web/commit/0ab67fc3e2694e73591dd581e1ad9448fc5e8cc9))

## [1.8.0](https://github.com/frfrisby/frisby-web/compare/v1.7.0...v1.8.0) (2026-12-15)


### Features

* **client:** Add per-call readTimeout(Duration) override to all non-streaming verb specs. ([#101](https://github.com/frfrisby/frisby-web/issues/101)) ([999d46e](https://github.com/frfrisby/frisby-web/commit/999d46ed95d6868d8d32b26014ec10c0be11955f))

## [1.7.0](https://github.com/frfrisby/frisby-web/compare/v1.6.0...v1.7.0) (2026-12-08)


### Features

* **client:** Support retryable file-based multipart uploads. ([#98](https://github.com/frfrisby/frisby-web/issues/98)) ([33000d8](https://github.com/frfrisby/frisby-web/commit/33000d8a68a8bf5c83eb07455e02ade357dc0105))


### Bug Fixes

* **client:** Close decompressed InputStream in JsonBodyHandler to avoid leak. ([#97](https://github.com/frfrisby/frisby-web/issues/97)) ([a7c284a](https://github.com/frfrisby/frisby-web/commit/a7c284a73f32aa8df7bd1cffd58b87a6a71b0180))
* **client:** Deduplicate FormPart argument-name literals (S1192). ([#99](https://github.com/frfrisby/frisby-web/issues/99)) ([207ce09](https://github.com/frfrisby/frisby-web/commit/207ce0942069fbd785b69db2eae018a9d787817d))
* **client:** Simplify decompressor validation; update stale noDuplicates doc. ([#95](https://github.com/frfrisby/frisby-web/issues/95)) ([369001a](https://github.com/frfrisby/frisby-web/commit/369001a276ca43cd9034bb166f69227cf5941fcd))

## [1.6.0](https://github.com/frfrisby/frisby-web/compare/v1.5.4...v1.6.0) (2026-10-26)


### Features

* Add a shared idle-stream watchdog with a unified idleTimeout across client, client-sse, and server. ([#83](https://github.com/frfrisby/frisby-web/issues/83)) ([c413ed7](https://github.com/frfrisby/frisby-web/commit/c413ed753011af1d414f79ac4f991c438cc5f6f4))
* **server-sse:** Add recurring scheduled events to SseEmitter, independent of the heartbeat. ([#86](https://github.com/frfrisby/frisby-web/issues/86)) ([cb95911](https://github.com/frfrisby/frisby-web/commit/cb95911b84668af09239cdb1720e31793eb58421))


### Bug Fixes

* **client:** Close leaked download streams to fix flaky StreamWatchdog coverage. ([#90](https://github.com/frfrisby/frisby-web/issues/90)) ([ce79036](https://github.com/frfrisby/frisby-web/commit/ce7903618e144b8fb18026cd7823073a1350443f))
* **oauth2-security:** Eliminate flaky interrupt-handling test in DefaultClientCredentialsSecurityProviderTest. ([#89](https://github.com/frfrisby/frisby-web/issues/89)) ([8efc366](https://github.com/frfrisby/frisby-web/commit/8efc366c4801cbf758db54a901e91cab1de4b0e0))
* **server:** Stop leaking Jetty jar-FileSystem mounts for classpath static assets. ([#88](https://github.com/frfrisby/frisby-web/issues/88)) ([f2f9357](https://github.com/frfrisby/frisby-web/commit/f2f93576f7ef116d33ca19dc3538d05c30c18a92))
* **virtual-threads-smoke-tests:** Use try-with-resources for Counting VirtualThreadExecutor. ([#91](https://github.com/frfrisby/frisby-web/issues/91)) ([02bf346](https://github.com/frfrisby/frisby-web/commit/02bf346e7d8dd25019ac69c5fee345f13d8e184e))

## [1.5.4](https://github.com/frfrisby/frisby-web/compare/v1.5.3...v1.5.4) (2026-10-10)


### Documentation

* **sse:** Document heartbeat/event-send concurrency safety guarantee. ([#79](https://github.com/frfrisby/frisby-web/issues/79)) ([83c5105](https://github.com/frfrisby/frisby-web/commit/83c51052b2d7862b632f56f45c20e1445b78a298))

## [1.5.3](https://github.com/frfrisby/frisby-web/compare/v1.5.2...v1.5.3) (2026-10-07)


### Bug Fixes

* **server:** Harden SPA fallback and align it with static asset behavior. ([#74](https://github.com/frfrisby/frisby-web/issues/74)) ([b78496b](https://github.com/frfrisby/frisby-web/commit/b78496b5a6d6b8fa2a20be6d9da3c9b24bf8c859))
* Updated Jackson dependency to the latest version to address recent vulnerabilities. ([#72](https://github.com/frfrisby/frisby-web/issues/72)) ([ea75c76](https://github.com/frfrisby/frisby-web/commit/ea75c76c072b2c16b4b670b232ee77117c066640))

## [1.5.2](https://github.com/frfrisby/frisby-web/compare/v1.5.1...v1.5.2) (2026-09-25)


### Bug Fixes

* **sse:** Prevent premature SSE stream timeouts and reconnect storms. ([#69](https://github.com/frfrisby/frisby-web/issues/69)) ([dd5f241](https://github.com/frfrisby/frisby-web/commit/dd5f241af8e09bdd4d3705254aa13c577a357e91))


### Documentation

* **poms:** Add descriptive names and descriptions to all published module POMs. ([#67](https://github.com/frfrisby/frisby-web/issues/67)) ([c7d7b92](https://github.com/frfrisby/frisby-web/commit/c7d7b92e58e8f174fe031a57d1dd74e6ae57c408))

## [1.5.1](https://github.com/frfrisby/frisby-web/compare/v1.5.0...v1.5.1) (2026-09-11)


### Bug Fixes

* **client-sse:** Add SSE observability - pipeline stats, reconnect/metrics events via SseListenerObserver. ([#64](https://github.com/frfrisby/frisby-web/issues/64)) ([e42369b](https://github.com/frfrisby/frisby-web/commit/e42369ba6977b53237b120546d56a43065f52597))
* **client:** Complete retry context redesign and align docs/tests. ([#63](https://github.com/frfrisby/frisby-web/issues/63)) ([bbcfcf2](https://github.com/frfrisby/frisby-web/commit/bbcfcf266d052e37893ed794f0521d992d6c525b))


### Documentation

* **readme:** Add high-level SSE module and documentation coverage. ([#61](https://github.com/frfrisby/frisby-web/issues/61)) ([2cdedba](https://github.com/frfrisby/frisby-web/commit/2cdedba67e844c5d4328a7f6b8ef0ce2c1b4dfc7))

## [1.5.0](https://github.com/frfrisby/frisby-web/compare/v1.4.0...v1.5.0) (2026-09-08)


### Features

* **server:** Implement static assets API and logging enhancements ([#53](https://github.com/frfrisby/frisby-web/issues/53)) ([5f4b037](https://github.com/frfrisby/frisby-web/commit/5f4b037c4fdcb2f0ccdf6f987c03f67bde745e03))
* **sse:** Add end-to-end SSE support across client and server modules. ([#57](https://github.com/frfrisby/frisby-web/issues/57)) ([bfed895](https://github.com/frfrisby/frisby-web/commit/bfed895056dcfe8fc37de8a29053d0285777e864))

## [1.4.0](https://github.com/frfrisby/frisby-web/compare/v1.3.4...v1.4.0) (2026-07-29)


### Features

* **server:** Introduce HttpVerb enum for type-safe method specification. ([#49](https://github.com/frfrisby/frisby-web/issues/49)) ([980368d](https://github.com/frfrisby/frisby-web/commit/980368dfeca46bbbaede41272cb92937a3534149))

## [1.3.4](https://github.com/frfrisby/frisby-web/compare/v1.3.3...v1.3.4) (2026-07-29)


### Bug Fixes

* **server:** Removed duplicate argument name strings and increased unit test coverage. ([#46](https://github.com/frfrisby/frisby-web/issues/46)) ([af17443](https://github.com/frfrisby/frisby-web/commit/af174430ad0f80eba28d02bfc8ba3cf62707a53a))

## [1.3.3](https://github.com/frfrisby/frisby-web/compare/v1.3.2...v1.3.3) (2026-07-29)


### Bug Fixes

* Allow custom Accept header and improve exception handling. ([#43](https://github.com/frfrisby/frisby-web/issues/43)) ([9894cb8](https://github.com/frfrisby/frisby-web/commit/9894cb8ca64dfcea63e8d96e482b44b06244e5bf))

## [1.3.2](https://github.com/frfrisby/frisby-web/compare/v1.3.1...v1.3.2) (2026-07-28)


### Bug Fixes

* **server:** Add Endpoint to RequestCompletedEvent. ([#40](https://github.com/frfrisby/frisby-web/issues/40)) ([c6aa30c](https://github.com/frfrisby/frisby-web/commit/c6aa30c020892bb2abe5e30ab906c7eada7af67c))

## [1.3.1](https://github.com/frfrisby/frisby-web/compare/v1.3.0...v1.3.1) (2026-07-27)


### Bug Fixes

* **client:** Add convenience constructors to all exception classes. ([#38](https://github.com/frfrisby/frisby-web/issues/38)) ([1e6c1cf](https://github.com/frfrisby/frisby-web/commit/1e6c1cfe26199b8bc7ef481ec5b8e0c58a2b2b0b))
* Suppress deployment of root aggregator POM. ([#36](https://github.com/frfrisby/frisby-web/issues/36)) ([ac316ec](https://github.com/frfrisby/frisby-web/commit/ac316eceb59854aa18edb707960f80d36de4a676))

## [1.3.0](https://github.com/frfrisby/frisby-web/compare/v1.2.0...v1.3.0) (2026-07-27)


### Features

* **bom:** pin frisby-core, Jetty, and Jersey BOMs in published BOM ([#33](https://github.com/frfrisby/frisby-web/issues/33)) ([59d80c7](https://github.com/frfrisby/frisby-web/commit/59d80c71b463ce33a0ef489049258374668f1365))

## [1.2.0](https://github.com/frfrisby/frisby-web/compare/v1.1.3...v1.2.0) (2026-07-23)


### Features

* **client:** Add first-class exceptions and public API for client retry policy. ([#30](https://github.com/frfrisby/frisby-web/issues/30)) ([24dceca](https://github.com/frfrisby/frisby-web/commit/24dceca8525c0ed2e3610095d1be844812ae122a))


### Bug Fixes

* **client:** Address Sonar issues — S2140, S3776, coverage gaps. ([#31](https://github.com/frfrisby/frisby-web/issues/31)) ([92aade9](https://github.com/frfrisby/frisby-web/commit/92aade9547f6871b8b64ed23de072abf063d12a7))
* Correct published Project URL and clarify README introduction. ([#28](https://github.com/frfrisby/frisby-web/issues/28)) ([f4f06c1](https://github.com/frfrisby/frisby-web/commit/f4f06c1fa9e0a66431a23215a88fae93b91e2b72))

## [1.1.3](https://github.com/frfrisby/frisby-web/compare/v1.1.2...v1.1.3) (2026-07-21)


### Bug Fixes

* Unit test for empty-password branch in Basic Auth decoder ([#25](https://github.com/frfrisby/frisby-web/issues/25)) ([4654a5f](https://github.com/frfrisby/frisby-web/commit/4654a5fffa8b2178c1408ab0bf25a306a0b499d2))

## [1.1.2](https://github.com/frfrisby/frisby-web/compare/v1.1.1...v1.1.2) (2026-07-21)


### Bug Fixes

* Fix Javadoc [@param](https://github.com/param) warnings for record compact constructors ([#21](https://github.com/frfrisby/frisby-web/issues/21)) ([eea11ca](https://github.com/frfrisby/frisby-web/commit/eea11ca6fb4f3ed909d95694662fd2864c8e4d43))

## [1.1.1](https://github.com/frfrisby/frisby-web/compare/v1.1.0...v1.1.1) (2026-07-21)


### Bug Fixes

* Address remaining Sonar issues and close coverage gaps in server module. ([#12](https://github.com/frfrisby/frisby-web/issues/12)) ([9108780](https://github.com/frfrisby/frisby-web/commit/9108780fedc25d2df24a3a8cfeccc0e964d2e5d1))
* Address remaining SonarCloud maintainability issues in client module. ([#10](https://github.com/frfrisby/frisby-web/issues/10)) ([3ea52dc](https://github.com/frfrisby/frisby-web/commit/3ea52dc3b7de5b06266a9911dfffbe989a7fe841))
* Address Sonar issues in oauth2-security module. ([#13](https://github.com/frfrisby/frisby-web/issues/13)) ([aec8ebc](https://github.com/frfrisby/frisby-web/commit/aec8ebc0a694713fd7232c189d5a7fb90a0f86df))
* Address Sonar issues in server-basic-security module. ([#14](https://github.com/frfrisby/frisby-web/issues/14)) ([de39e90](https://github.com/frfrisby/frisby-web/commit/de39e906027e69a1a17e82135d3a2757cafcae78))
* Address SonarCloud maintainability issues. ([#9](https://github.com/frfrisby/frisby-web/issues/9)) ([cbf3f83](https://github.com/frfrisby/frisby-web/commit/cbf3f836d502ee476afcfe40546f394892236c47))
* Address SonarCloud quality issues. ([#7](https://github.com/frfrisby/frisby-web/issues/7)) ([e9eaacc](https://github.com/frfrisby/frisby-web/commit/e9eaacc18283e25fc633630fd3ab5b248c8d42ab))
* Exclude test-log and test-support modules from Sonar analysis. ([#16](https://github.com/frfrisby/frisby-web/issues/16)) ([f8233aa](https://github.com/frfrisby/frisby-web/commit/f8233aa2ef296a67e97ac70b3a1f054a66827fa8))
* Move S110 suppression to root pom to resolve Sonar module-level warning. ([#15](https://github.com/frfrisby/frisby-web/issues/15)) ([1459481](https://github.com/frfrisby/frisby-web/commit/1459481761a9263497135f803b7c5c5bf99878fb))

## [1.1.0](https://github.com/frfrisby/frisby-web/compare/v1.0.0...v1.1.0) (2026-07-20)


### Features

* Initial release. ([#3](https://github.com/frfrisby/frisby-web/issues/3)) ([b5bfd0b](https://github.com/frfrisby/frisby-web/commit/b5bfd0b29c4487421c36f3fde6d7f0c8e0a2ad57))
