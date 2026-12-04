<!--
Licensed to the Apache Software Foundation (ASF) under one or more
contributor license agreements.  See the NOTICE file distributed with
this work for additional information regarding copyright ownership.
The ASF licenses this file to You under the Apache License, Version 2.0
(the "License"); you may not use this file except in compliance with
the License.  You may obtain a copy of the License at

     https://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.
-->

Changelog
=========

Version 0.14.4
--------------

Mostly a bug fix release.  Some changes may lead to new errors being reported
in code that previously passed NullAway.

* Resolve the implicit receiver of a call inside an anonymous class (#1954)
* Constrain enclosing type arguments in generic method inference (#2022)
* Keep individually passed varargs out of a top-level PolyNull varargs location (#2035)
* Report unboxing of nullable Iterable elements in enhanced-for loops (#2047)
* Model getProperty return nullness from its default value (#2062)
* Recognize @MonotonicNonNullDecl as a @MonotonicNonNull annotation (#2054)
* Treat a primitive-typed expression as non-null even when its declaration is @Nullable (#2056)
* Skip FluentFutureHandler in JSpecify mode (#2066)
* Don't generate assignment context constraints for result-discarding expression lambda (#2060)
* Skip type-argument nullness checks of method references against unmarked functional interfaces (#2074)
* Check expression-body lambda returns against unannotated interface methods (#2052)
* Skip type-argument nullness checks of overrides and explicit lambda parameters against null-unmarked methods (#2072)
* Avoid recomputing dataflow for constructors and initializers by @agrieve (#2079)
* Honor explicit type-use `@Nullable` annotations on lambda parameters (#2071)
* Pin flow-sensitive nullness after parameter assignments (#2077)
* Preserve nullable upper bound when passing arguments through a raw receiver by @samuelcney (#2083)
* Preserve nullability of intersection bounds (#1972)
* Store and reuse `TreePath`s to `var`-declared variables (#2094)
* Fix NPE for captured wildcard of non-static inner class by @adityaanikam (#2097)
* Restore wildcard bound annotations through matching supertypes (#2104)
* Skip redundant/misleading checks after unboxing by @jeffrey-easyesi (#2123)
* Read array element nullness from the type when the array has no symbol (#2130)
* Read nested array nullness of locals for array writes before JDK 27 (#2131)
* Apply the qualifier's type arguments to qualified inner class creation (#2136)
* Preserve explicit class exclusions across nested null marking (#2151)
* Report malformed contracts without crashing analysis by @codingkiddo (#2149)
* Accept `? extends T` reads and enhanced-for elements of type `T` where `T` is expected (#2069)
* Stop rerunning dataflow on safe-init helpers, @EnsuresNonNull methods, and stream filters (#2139)
* Maintenance
  - Update Gradle to 9.8.2 (#2110)
  - Update build plugins (#2111, #2167)
  - Update library and test dependencies (#2024, #2106, #2107, #2108, #2109, #2114, #2115, #2116, #2117, #2118, #2120, #2121, #2122, #2168)
  - Update GitHub Actions (#2112, #2119, #2169, #2170, #2171)
  - Update third-party projects built in CI (#2076, #2105, #2147)
  - Add regression tests for enum super calls, restrictive varargs, and JDK models (#2028)
  - Test that a nullable assignment to a final field is reported only at the assignment (#2031)
  - Test castToNonNull library models with extra arguments in initializers (#2032)
  - Test requireNonNullElse inference with and without the JSpecify JDK models (#2033)
  - Test wildcard return types in JarInfer astubx signatures (#2036)
  - Enable the test for a call on a new expression with a @Nullable type argument (#2037)
  - Assert the @Nullable type argument inferred for a var diamond local (#2041)
  - Add regression tests for cast map reads and nullable Supplier type arguments (#2046)
  - Update configuration for building Caffeine integration test (#2049)
  - Build reactor-core and spring-batch with the NullAway snapshot in CI (#2067)
  - Compile third-party projects with compileAllJava instead of assemble (#2068)
  - Test @EnsuresNonNull on a guard that throws instead of assigning the field (#2055)
  - Cleanup: centralize lambda and method-reference type lookup (#2070)
  - Extract common functions for checking top-level nullness compatibility at pseudo-assignments (#2089)
  - Show Gradle errors when pre-commit hook fails by @GabrielPdoCarmo (#2092)
  - Fix typo 'overriden' to 'overridden' in NullAway.java by @siddiqueirshad (#2135)
  - Cut CodeRabbit review output down to the findings (#2148)
  - Stop CodeRabbit from adding a summary to PR descriptions (#2152)
  - Add AGENTS.md rules against repeated analysis work and recursion cycles (#2138)
  - Add Vavr to the third-party CI regression builds (#2154)
  - Measure diff coverage and diff mutation testing with the cribro plugin (#2157)
  - Highlight Java test sources in IntelliJ with a language injection (#2163)

Version 0.14.3
--------------

Many bug fixes in this release.  Thanks especially to @vlsi and @subhramit for
all the contributions!  As they are now committers, their many contributions are
not credited individually below.

Two bug fixes of note are #2005 and #2003, which may lead to new warnings even
outside JSpecify mode.

We have also added initial support for `@PolyNull` in library models in #1813.
We will continue to enhance this support, but it should be helpful in removing
some false positives from `JSpecifyExperimental` mode.

* Allow configuring suppression-remover source encoding (#1894)
* Compute a call's executable type once per generic inference by @ericschlarmann (#1896)
* Skip nested annotation restoration from raw source types (#1898)
* Refine argument nullness after Objects.equals calls by @Beluomini (#1900)
* Keep nullable map values nullable after `containsKey` (#1902)
* Read nullable fields from JSpecify JDK models into astubx (#1901)
* Avoid initialization-check crashes in `@NullMarked` constructors by @ZedingZhang (#1929)
* Store types of implicit lambda parameters during inference (#1930)
* Compute erasure before binary promotion (#1935)
* Preserve captured type variables during constraint generation (#1941)
* Cache conversion of MethodSymbols to MethodRefs (#1964)
* Restore nullness annotations from implicit wildcard bounds (#1967)
* Use call-specific generic inference variables (#1965)
* Account for nullable map values in getOrDefault (#1985)
* Fix crash in map callbacks after an unmarked or suppressed filter predicate (#1996)
* Strip reference casts when computing access paths (#1997)
* Handle negated null checks in multi-argument boolean contracts (#1998)
* Skip parentheses around a lambda or method reference passed to unmarked code (#1999)
* Fix crash on method references to annotated array types (#2000)
* Skip a lower-bounded wildcard when restoring annotations on a call type (#2001)
* Strip parentheses before handlers match stream callbacks and boolean literals (#2002)
* Check explicitly typed lambda parameters against unmarked interface methods (#2003)
* Add PolyNull library models and apply them to Optional.orElseGet and Map.computeIfAbsent (#1813)
* Report unboxing of a @Nullable operand inside a primitive conditional expression (#2005)
* Report unboxing of a @Nullable result inside a primitive switch expression (#2006)
* Fix crash on null-marked code nested in unmarked lambdas and local classes (#2007)
* Strip parentheses before the futures and gRPC handlers match an argument (#2010)
* Recognize boolean constants behind a cast in EnsuresNonNullIf and stream filters (#2011)
* Treat a parenthesized lambda or method reference like an unwrapped one in generics checks (#2012)
* Recognize a cast null check in a boolean contract argument (#2013)
* Keep the access path of a map key, call argument, or array index cast to its own type (#2014)
* Check nested nullness of explicitly typed lambda parameters (#2015)
* Keep distinct constant map keys and call arguments on distinct access paths (#2016)
* Apply conditional library return models to method references (#1968)
* Reject conflicting fixed parameter models regardless of PolyNull (#2025)
* Keep the boxing wrapper in the identity of a variable map key (#2017)
* Maintenance
  - Report diff coverage after each test run, quoting the changed lines the run did not execute and the branches it took one way, and writing the whole report to `<module>/build/reports/diff-coverage/test.txt`; a `// diff-coverage: ignore` comment moves a line out of that list without changing the counts (#1833)
  - Update Gradle to 9.8.1 (#1915, #1959)
  - Update build plugins (#1878, #1917, #1918, #1969)
  - Update library and test dependencies (#1884, #1885, #1921, #1922, #1923, #1925, #1927, #1970, #1973, #1974, #1976, #1977, #1978, #1981)
  - Update GitHub Actions (#1920, #1928, #1979)
  - Decouple build, lint and test CI checks (#1906)
  - Update instructions for building jspecify-jdk.astubx (#1914)
  - Add script to re-generate jspecify-jdk.astubx (#1916)
  - Update dependency python to 3.14 (#1924)
  - Update NullAway JMH benchmark to 0.14.2 (#1962)
  - Add pitestDiff to mutation-test the lines a branch changed (#1975)
  - Tell agents that Error Prone reports every mismatched test line (#2018)
  - Update JSpecify JDK astubx (#2020)
  - Keep git maintenance from racing temp directory cleanup in buildSrc tests (#2008)
  - Pin oracle-actions/setup-java to the v1.5.0 tag (#2021)
  - Build third-party projects at pinned commits with patches until upstream merges fixes (#2026)
  - Enable zizmor job for merge queue (#2039)

Version 0.14.2
--------------

This release adds `JSpecifyUnrecognizedAnnotationLocation`, an opt-in check that reports
nullness annotations in locations JSpecify does not recognize.  See further documentation
on the wiki: https://github.com/uber/NullAway/wiki/JSpecify-Support#jspecifyunrecognizedannotationlocation-checker

Not packaged in the release, but we have also added a script to remove unnecessary NullAway
suppressions to the repo: https://github.com/uber/NullAway/tree/master/scripts/nullaway-suppression-remover
We expect this to be a useful script to run after NullAway updates, to check if
NullAway improvements make some suppressions unnecessary.

Also of note, NullAway now more precisely detects whether the JDK used for the build properly
supports reading type use annotations from bytecode, particularly important for JSpecify
mode.  This may lead NullAway to crash on certain build configurations that were
unsupported before but we were not detecting precisely.

Beyond the above, this release includes further fixes for JSpecify mode and
JSpecifyExperimental, especially for wildcard bounds and multi-dimensional  arrays,
along with other bug fixes.

Finally, we have re-enabled pushing snapshot builds to the Sonatype snapshots repository,
which should ease testing NullAway versions between releases.

* Small optimization for stream handlers (#1774)
* Check wildcard generics handling flag for enhanced for loops (#1786)
* Cover anonymous class type arguments and modeled call-site returns by @vlsi (#1777)
* Write the full encoded byte array when serializing TSV/XML rows #1788 by @AzazelSensei (#1798)
* Fix @RequiresNonNull override error message to list the extra fields added by the child method by @Beluomini (#1751)
* Model Stream.takeWhile (+ reactive equivalents) like .filter by @jeffrey-easyesi (#1809)
* Add `JSpecifyUnrecognizedAnnotationLocation`, an opt-in check that reports nullness annotations in locations JSpecify does not recognize by @vlsi (#1787)
* Detect support for the addTypeAnnotationsToSymbol flag on JDK 17 / 21 (#1794)
* Fix `RequireExplicitNullMarking` diagnostics repeating the check name, so a report no longer begins with `[RequireExplicitNullMarking] [RequireExplicitNullMarking]` by @vlsi (#1815)
* Less conservative handling of raw array types (#1807)
* Fix crasher example from Caffeine (#1820)
* Add a script to remove unnecessary NullAway suppressions (#1803)
* Use LinkedHashMap / LinkedHashSet for determinism (#1796)
* Prevent classloader closure from interrupting stubx reads (#1830)
* Preserve non-null type variables through wildcard capture (#1837)
* Treat Maven plugin parameters as externally initialized by @ZedingZhang (#1848)
* Do not treat type variables from the caller as inference variables (#1824)
* Prevent recursion on self-referential wildcard bounds during inference by @adityaanikam (#1843)
* Avoid stale wildcard bounds after javac supertype inspection (#1849)
* Preserve contextual bounds for recursive wildcard captures (#1853)
* Restore effective wildcard upper bounds for invocation types (#1855)
* Preserve wildcard component types for array element assignments (#1857)
* Lazily allocate maps to detect wildcard cycles (#1888)
* Preserve all dimensions of multi-dimensional array creation expressions in JSpecify mode by @dbwiddis (#1711)
* Fix false positives for Spring SpEL expressions using `null` in comparisons by @Beluomini (#1750)
* Apply covariant array subtyping at every dimension by @dbwiddis (#1889)
* Maintenance
  - Remove outdated Spark test (#1772)
  - Disable Jacoco by default (#1773)
  - Document MethodRef overload signatures in the sample library model #1016 by @AzazelSensei (#1779)
  - Migrate CoreTests to addSourceLines by @abdeltaehass (#1765)
  - Fix builds from a linked git worktree by skipping installGitHooks by @vlsi (#1776)
  - Add tests for JPA mixed access type and anonymous-class callbacks in Map.forEach by @Beluomini (#1752)
  - Add test case for issue #1799 (#1806)
  - Document PR squash merging and commit headline style in AGENTS.md by @vlsi (#1810)
  - Require an `Assisted-by:` commit trailer for AI-assisted work by @vlsi (#1811)
  - Set up zizmor-action by @ZedingZhang (#1816)
  - Tweak CI configuration to prepare for enabling merge queue (#1818)
  - Set up Renovate and validate its configuration in CI by @vlsi (#1827)
  - Move compilation-unit cleanup out of class matching (#1831)
  - Store the nullness analysis in a NullAway field instead of the javac context by @abdeltaehass (#1832)
  - Print the failure message and stack trace for a failing test (#1835)
  - Add `Assisted-by:` text to the PR template and CONTRIBUTING.md (#1838)
  - Remove code using `getRawTypeAttributes` in `GenericsChecks` (#1844)
  - Replace deprecated `addSourceFile` calls in AndroidTest by @jabrailkhalil (#1839)
  - Test NullAway on JDK 27 (#1852)
  - Update to Gradle 9.7.1 (#1858)
  - Harden GCP benchmark workspace handling (#1865)
  - Update GitHub Actions and zizmor-action (#1860, #1861)
  - Update Checker Framework dependencies (#1863, #1869)
  - Update build plugins (#1864, #1868, #1873, #1874)
  - Update library and test dependencies (#1866, #1867, #1870, #1871, #1872, #1876, #1877, #1879, #1880, #1881, #1882, #1883)
  - Remove the versions plugin (#1886)
  - Update the Caffeine JMH benchmark to 3.3.0 and re-enable its compilation test by @abdeltaehass (#1887)
  - Publish snapshots to Maven Central (#1890)
  - Add missing dependencies for the Maven Central shadow publication task (#1891)
  - Add a workflow for cutting releases (#1892)

Version 0.14.1
--------------

Several bug fixes in this release, particularly for `JSpecifyExperimental`.
Thanks to all who tested out this mode, reported bugs, and contributed!  Please
continue to test and send feedback.  See the 0.14.0 release notes below for
more information on `JSpecifyExperimental`.

* Fix restoring nullness annotations from an unbounded wildcard to a captured type (#1717)
* JSpecify: support anonymous diamond classes by @subhramit (#1710)
* Fix attribute errors reported during dataflow (#1736)
* Apply library models to an overridden method type when checking overrides (#1722)
* Deduplicate generic inference failure warnings (#1741)
* Preserve nested nullness annotations through inheritance (#1742)
* Fix crash for generic qualifiers in method references (#1744)
* Cache immutable stubx library models (#1745)
* Allow nullable method references for void functions (#1747)
* Preserve nested nullness in enhanced-for variable types (#1748)
* Track nullable elements in enhanced-for dataflow (#1749)
* Honor ignored methods in null-marked library models (#1753)
* Avoid crashes on malformed `@Contract` arity (fixes #1726) (#1756)
* Inherit null-implies-null models across overrides (#1758)
* Fix inference for annotated type variable uses (#1759)
* Preserve contract unreachability across store joins (#1761)
* Prevent recursion on self-referential wildcard bounds (#1763)
* Work around pre-JDK-25 limitations in reading upper bounds from wildcard arguments in bytecode (#1764)
* Improve diagnostics for non-null type variable bounds (#1770)
* Fix override checks for method type variables bounded by a class type variable by @pivovarit (#1775)
* Maintenance
  - Migrate FrameworkTests to `addSourceLines` by @abdeltaehass (#1712)
  - Attribute errors reported during dataflow to the right file by @vlsi (#1734)
  - Disable CodeRabbit summaries (#1755)
  - Add tests for overrides of `Collection.toArray` (#1757)
  - Assert the full set of diagnostics for annotated type-variable uses by @vlsi (#1768)
  - Document that a `nullImpliesNull` model applies to overriding methods by @vlsi (#1771)
  - Add tests for the JSpecify nullness operator by @vlsi (#1767)

Version 0.14.0
--------------

This release has significant improvements to JSpecify support, including
improved support for wildcards and integration of the standard library
nullability annotations from https://github.com/jspecify/jdk.  Much of this
new support is gated behind a new `JSpecifyExperimental` flag, which is off by
default.  We disable the flag by default since this new support leads to many
new errors in existing projects (mostly from the new JDK models), and because we
need more real-world testing before enabling it by default.  We encourage
projects to enable the `JSpecifyExperimental` flag (alongside JSpecify mode) and
to report any issues that arise.  We expect to turn `JSpecifyExperimental` on
by default in a future release.

Aside from the above, you may observe some newly reported warnings in JSpecify
mode, due to other checking improvements.

This release also removes the `LegacyAnnotationLocations` flag.  Type-use
annotations must now be placed correctly on qualified and array types, even
outside JSpecify mode, see details here:

https://github.com/uber/NullAway/wiki/JSpecify-Support#type-use-annotation-placement

Beyond the above, we had useful changes from a variety of new contributors;
thanks so much!

* Remove LegacyAnnotationLocations flag (#1640)
* Handle signature-polymorphic calls in InvocationArguments (#1644)
* Fix handling of reference to method with `@Nullable` parameter from library model (#1642)
* Enable JSpecify JDK models (under a flag) (#1641)
* Enable JSpecify JDK models for regression tests (#1646)
* Fix bug with lambdas assigned to locals with a wildcard in their type (#1647)
* Add JSpecifyExperimental configuration flag (#1648)
* Improve wildcard mismatch diagnostics for identical-looking types (#1627)
* Enable inference failure warnings in experimental mode, and fix related bug in library models (#1649)
* Fix inference bug with generic instance methods (#1654)
* Fixes related to captured types and inference (#1655)
* Augment NullAway error / fix serialization for Annotator auto fix mode by @nimakarimipour (#1322)
* More consistent checks for captured types (#1662)
* Update to JSpecify 1.0.1 (#1665)
* Add test for issue 1671 (#1673)
* Test case and fix for issue 1672 (#1674)
* Fix subtype checking for nested captured types (#1663)
* Handle interaction of captured types and library models (#1666)
* Follow-on fix for restoring annotation on captured type wildcards (#1667)
* Fix subtle issue with invalid TreePaths (#1681)
* Honor @Contract when a @Nullable method is used as a method reference by @Eljees (#1679)
* Defensively thread path into NestedTypeVarSubstitutionRepairVisitor (#1683)
* More TreePath hardening (#1684)
* Harden TypeSubstitutionUtils type copies (#1669)
* Handle unbound wildcards and interactions with captured types better (#1668)
* Improve error messages involving capture variables (#1675)
* Update JarInfer to skip synthetic methods (#1686)
* Fix bug with storing library model type variable upper bounds (#1687)
* Fixes for processing return array types and multi-dimensional array types in AstubxGenerator (#1689)
* Pretty-print substituted types in bad-override error messages by @dbwiddis (#1697)
* Add test for issue 1693 (#1698)
* JSpecify: support annotated type arguments from an enclosing class by @dbwiddis (#1699)
* Fix crash in @Contract dataflow init for zero-argument methods by @dbwiddis (#1701)
* Support method-based conditional library model postconditions by @Shankar-v27 (#1677)
* Update JSpecify JDK astubx (#1702)
* JSpecify: preserve array element nullability through requireNonNull by @kamilkrzywanski (#1645)
* Add positive test cases for annotations on generic method return types by @dbwiddis (#1704)
* Add regression test for inner classes inheriting enclosing type arguments by @dbwiddis (#1703)
* Fix JSpecify false negative when override narrows method type variable bound by @arimu1 (#1682)
* Fix bug with library-modeled return types, method references, and streams (#1706)
* Rename MethodInferenceResult to CallInferenceResult (#1692)
* Generalize generic-call inference internals to call expressions (#1707)
* Basic nullability inference for diamond constructor type arguments (#1708)
* Handle nested generic diamond call inference (#1544)
* Rename getExecutableTypeForInference and improve Javadoc (#1709)
* Maintenance
  - Add policy on AI-generated PRs (#1635)
  - Enable CodeRabbit reviews for all base branches (#1650)
  - Fix Javadoc errors and allow future Javadoc errors to fail the build (#1652)
  - Test on JDK 28 early access (#1653)
  - Update to latest Shadow plugin (#1658)
  - Remove duplicate NestedAnnotationInfo source from NullAway module (#1659)
  - Fix Javadoc warnings (#1660)
  - Fixes to JarInfer test harness and test inputs (#1670)
  - Address zizmor findings (#1676)
  - Update to Checker Dataflow 4.2.2 (#1678)
  - Convert various classes to records (#1685)
  - Update script to use snapshot builds in integration tests (#1691)
  - Replace deprecated addSourceFile calls with addSourceLines in FrameworkTests by @dbwiddis (#1695)
  - Migrate InitializationTests to addSourceLines by @abdeltaehass (#1694)
  - Migrate anonymous class test to addSourceLines by @terminalchai (#1696)

Version 0.13.8
--------------

Mostly minor bug fixes.  Note that NullAway now treats `Map.remove` as returning `@Nullable` (#1623), which may lead
to newly-reported warnings.

* Quote syntax element references in error messages by @AryamannSingh7 (#1620)
* Fix stream nullability propagation through sorted() (Fixes #1538) by @dyrpsf (#1610)
* Add support for reactor by @subhramit (#1599)
* Fix issue with passing poly expression to a function parameter with type from library model (#1614)
* Fix crash with library model @Nullable being applied to wildcard (#1615)
* Add more modeling for Optional (#1613)
* Update lombok section at README.md by @jevanlingen (#1624)
* Model Map.remove as nullable by @codingkiddo (#1623)
* Better support for conditional expressions in JSpecify mode (#1608)
* Fix issue with reading annotations on record constructor parameters due to javac bug (#1636)
* Maintenance
  - Update to Gradle 9.6.1 and AGP 9.3.0 (#1634)

Version 0.13.7
--------------

This is a minor bug fix release addressing a couple of issues observed in 0.13.6.

* Add support for filtering null objects from streams in #1597
* Report init warnings for JPA constructors with arguments in #1604
* Maintenance
  - Update release instructions in #1593
  - Switch code coverage aggregation to use built-in jacoco plugin by @subhramit in #1598
  - Bump Error Prone to 2.50.0 in #1601


Version 0.13.6
--------------

(NOTE: originally these notes appeared with the 0.13.5 release, but that release was pushed
incorrectly due to an error in our release process.)

Includes various bug fixes, particularly in JSpecify mode.  Also, the nullaway-annotations
artifact now includes a `@Contract` annotation.  NullAway also now has a built-in handler
to reason about field initialization in classes managed by Jakarta Persistence.

Work has begun on support  for wildcards in JSpecify mode.  Currently, this support is off
by default, guarded by the configuration flag `HandleWildcardGenerics`.  The support still
has multiple known bugs, and we do not yet recommend enabling it.

* Initial subtype checking for wildcards (#1520)
* Handle subtype checking for wildcard super bounds (#1547)
* Handle most remaining wildcard subtyping / containment cases (#1548)
* Test case for #1528 (#1556)
* Initial inference for wildcards (#1549)
* Fix wildcard inference bug with method references (#1553)
* Fix nullability for return and parameter wildcards (#1558)
* Test case for trick to assert chain of accesses is non-null (#1566)
* Improve inference failure error message (#1567)
* Adjust more TreePaths to have correct leaf before calling getTreeType (#1570)
* Add Contract annotation to nullaway-annotations by @codingkiddo (#1569)
* Run inference for generic method calls nested inside receivers (#1571)
* Refactor hasAnyAnnotationMatching method (#1583)
* Improve handling of `var`-declared local variables (#1573)
* Compensate for more annotations inserted by `javac` (#1574)
* Enable test for issue 1500 and add comment (#1560)
* Use ground target types when handling lambdas and method refs passed to generic methods (#1575)
* Fix for unbounded wildcard passed to `@NullUnmarked` type variable (#1577)
* Detect and warn on annotations directly on wildcard types (#1579)
* Enable HandleWildcardGenerics flag when building NullAway (#1586)
* Report error when @Initializer is used on a constructor by @Vinu2111 (#1546)
* Add a handler for Jakarta Persistence to reason about field initialization (#1584)
* Revert "Report error when @Initializer is used on a constructor (#1546)" (#1588)
* Maintenance
  - Use Jacoco 0.8.15 snapshot (#1550)
  - Update to Gradle 9.5.0 (#1554)
  - Test with latest Error Prone snapshot on CI (#1555)
  - Add Spring Boot as an integration test (#1557)
  - Enable generic bytecode tests on JDK 17 (#1561)
  - Update spotless and guava-latest deps, removed unused semver4j (#1562)
  - Use text blocks in more tests (#1563)
  - Use text blocks for addInputLines and addOutputLines calls (#1564)
  - Use Temurin JDK 17 always in CI (#1565)
  - Tell agents not to run multiple Gradle builds in parallel (#1582)
  - Update Codecov action to v6 (#1587)

Version 0.13.5
--------------

DO NOT USE THIS RELEASE.  It was pushed incorrectly due to an error in our release process.
Please use version 0.13.6 instead.

Version 0.13.4
--------------

Fixes a couple of crashes when running NullAway on JDK 27 ea builds.  Also modularizes the annotations jar.

* Modularize the annotations JAR by @anthonyvdotbe (#1537)
* Test on JDK 27 EA (#1540)
* Fix crash on JDK 27 (#1541)
* Maintenance
  - Run regression tests on JDK 26 (#1526)
  - Refactor ThriftTests and Java8Tests to use addSourceLines instead of deprecated addSourceFile by @nanookclaw (#1517)
  - Update to WALA 1.7.1 (#1539)

Version 0.13.3
--------------

Quick follow-up release to 0.13.2 to fix a crash (#1523).

* Add @InjectSoftAssertions to default excluded field annotations by @is-ivanov (#1516)
* Fix check for enclosing `NewClassTree` (#1524)
* Maintenance
  - Remove `onOverrideMethodInvocationVarargsArrayNullability` handler method (#1518)
  - Update to Checker Framework 4.0.0 (#1519)

Version 0.13.2
--------------

Various bug fixes in this release and better JSpecify support.

* Fix for explicitly-typed lambda parameters in JDK 24+ (#1452)
* Improve handling of wildcard upper bounds in generic method inference by @dhruv-agr (#1454)
* Add default support for @PostConstruct as an initializer annotation (#1459)
* Include nested annotation information in astubx files when loading external library models by @haewiful (#1456)
* JSpecify: assume NONNULL in generic method inference for unconstrained type variables (#1471)
* JSpecify: improve inference for generic methods based on method reference arguments (#1438)
* Improve printing of annotated type variables in error messages (#1478)
* Initial handling of constructor diamond operators (#1464)
* Handle restrictive type-use `@NonNull` annotations on varargs array (#1484)
* Test case for issue 1493 (#1496)
* Fix library modeling for varargs arrays (#1485)
* Re-introduce annotations elided by `javac` for certain cases (#1473)
* JDK javac plugin: properly handle nested annotations on array parameter types and varargs (#1497)
* Print only `@Nullable` type use annotations in error messages (#1507)
* Better handling of method references passed to generic methods in JSpecify mode (#1499)
* Support for Spring's @Value annotation (#1505)
* Fix crash with captured array types (#1508)
* Maintenance
  - Update comments in NullabilityUtil#hasAnyAnnotationMatching (#1457)
  - Update to Gradle 9.3.1 (#1458)
  - Update to Error Prone 2.47.0 (#1461)
  - Switch InvocationAndContext to be a record (#1463)
  - Upgrade GitHub Actions for Node 24 compatibility by @salmanmkc (#1465)
  - Upgrade GitHub Actions to latest versions by @salmanmkc (#1466)
  - Bump various dependencies (#1469)
  - Use text blocks in `CustomLibraryModelsTests` (#1482)
  - Update Error Prone and EP plugin (#1486)
  - Update to Gradle 9.4.0 (#1491)
  - Minor cleanup, no behavior changes by @armandino (#1487)
  - Update to Error Prone 2.49.0 (#1514)

Version 0.13.1
--------------

* Improve verification of !null -> !null contracts (#1441)
* Substitute inferred `@NonNull` types for generic method inference (#1445)
* Better support for some contracts with boolean argument constraints (#1447)
* Maintenance
  - Add junit-framework as another integration test (#1446)

Version 0.13.0
--------------

NullAway now requires a minimum of JDK 17 and Error Prone 2.36.0 to run; we bump the version to 0.13.0 to reflect these
updated requirements.  There are also many improvements to JSpecify mode support, and several nice changes and
improvements from first-time contributors.

* Support added for JUnit's @TempDir by @romainmoreau (#1387)
* Use OptimizedLibraryModels for method type variable upper bounds (#1388)
* Add @InjectWireMock as known excluded field annotation (#1391)
* Require JDK 17 to run NullAway (#1394)
* Support adding nested nullability annotations in library models (#1407)
* Add library model for AtomicReferenceFieldUpdater (#1409)
* Correctly get parameter types for a lambda whose type was inferred (#1348)
* Add Mockito annotations to default excluded field annotations by @murdos (#1418)
* Properly identify annotations directly on the array element type of a Symbol (#1419)
* Update to Checker Framework 3.53.0 (#1429)
* JSpecify: Apply annotations on type variables to lambdas in more cases (#1428)
* Migrate AutoValue to  Records by @rishikraj990 (#1415)
* Bump minimum Error Prone version to 2.36.0, and add detection of nullable dereference by switch expressions (#1427)
* JSpecify: Improve handling of method references (#1430)
* Allow suppressing nullaway on individual parameters by @jackwickham (#1436)
* Update jdk-javac-plugin to contain nested annotations by @haewiful (#1432)
* Maintenance
  - Delete code to generate library models from source (#1385)
  - Refactor: Migration to Version Catalog completed by @vitinh0z (#1386)
  - Bump Gradle to 9.2.1 (#1392)
  - Update to Error Prone 2.45.0 (#1401)
  - Stop matching switch expression kind using strings (#1404)
  - Refactoring: clarify docs and naming for RestoreNullnessAnnotationsVisitor (#1406)
  - Refactoring: rename method and field (#1405)
  - Run NullAway on jdk-javac-plugin code (#1408)
  - Clarify comment in test (#1411)
  - Enable PatternMatchingInstanceOf check and fix all warnings (#1412)
  - Enable StatementSwitchToExpressionSwitch check and fix all warnings (#1413)
  - bump and remove some dependencies (#1414)
  - Update minimum supported Error Prone version to 2.25.0 (#1421)
  - Update CI to run builds on JDK 25 (#1422)
  - Various cleanups suggested by IntelliJ (#1423)
  - Convert test data in main NullAway tests to use text blocks (#1424)
  - Refactor CoreTests and UnannotatedTests to use addSourceLines and inline test data by @cobayo (#1426)
  - Refactor ContractsTests to use Java text blocks by @cobayo (#1435)
  - Update Error Prone and errorprone-plugin versions (#1434)

Version 0.12.15
---------------

NullAway now includes a BOM artifact `com.uber.nullaway:nullaway-bom`.  Otherwise, this release contains a few bug
fixes and improvements to JSpecify support.

* Fix URL for RequireExplicitNullMarking checker (#1369)
* Handle annotations on type variables in return and field types (#1371)
* Change how recursive calls to dataflow are detected (#1374)
* JSpecify: use type on identifier when its type is a type variable (#1378)
* Include method type parameters in astubx files. by @haewiful (#1370)
* Create nullaway-bom project (#1130) by @lpireyn (#1380)
* Run dataflow analysis on bodies of lambdas passed to generic methods (#1375)
* Maintenance
  - Remove BaseNoOpHandler and replace with default methods in Handler (#1376)

Version 0.12.14
---------------

This release fixes a bug where the new `RequireExplicitNullMarking` check was not fully disabled by default.  It also includes a couple of performance optimizations to reduce NullAway overhead.

* Various optimizations (#1358)
* Don't report matches from RequireExplicitNullMarking when run at SUGGESTION level (#1365)
* Optimize methods that check for annotations on a Symbol (#1362)
* Tune warning message for RequireExplicitNullMarking (#1366)
* Maintenance
  - Fix arg concatenation bug in JMH (#1357)
  - Move wildcard-related tests to a separate test class (#1361)

Version 0.12.13
---------------

NullAway now includes a new Error Prone checker, `RequireExplicitNullMarking`,
that checks that every class is explicitly `@NullMarked` or `@NullUnmarked` (at the class or package level), so code
is not left `@NullUnmarked` unintentionally.  The check is disabled by default.  See [the docs](https://github.com/uber/NullAway/wiki/JSpecify-Support#requireexplicitnullmarking-checker)
for further details.

NullAway also includes support for a new `@PureExceptLambda` annotation, contributed by @FxMorin, to tell NullAway
to preserve nullability information from the enclosing method when analyzing the body of certain lambdas.
See [the docs](https://github.com/uber/NullAway/wiki/Supported-Annotations#pureexceptlambda) for details.

* Use passed-in `TreePath` in one more place when available (#1329)
* Checker to ensure explicit null marking of every class (#1323)
* Bound size of alreadyRunAnalyses cache to be consistent (#1334)
* Improve inference for generic methods with lambda argument containing return statements by @dhruv-agr (#1337)
* Add `PureExceptLambda` annotation by @FxMorin (#1325)
* Support marking method type variable upper bounds as `@Nullable` in library models (#1345)
* Method name parsing in `ExternalStubxLibraryModels` class is missing a corner case by @haewiful (#1344)
* Better fix for dataflow analysis caching (#1353)
* Maintenance
    - Add package-info files with @NullMarked (#1331)
    - Speed up buildWithNullAway task (#1330)
    - Enable the VoidMissingNullable checker and autofix all extant warnings (#1332)
    - Bump JDK version to 25 for integration tests (#1336)
    - Switch Coderabbit to assertive mode (#1338)
    - Enable EqualsMissingNullable check and fix all extant warnings (#1339)
    - Bump to AutoValue 1.11.1 (#1340)
    - Update Caffeine benchmark (#1342)
    - Add a test for a useless @Contract (#1346)
    - Test case for wildcards in Generic Method with Lambda Arguments by @dhruv-agr (#1349)
    - Add initial AGENTS.md file (#1352)

Version 0.12.12
---------------

This release fixes a severe performance regression introduced in NullAway 0.12.11 and we encourage all users of 0.12.11 to upgrade.

* Address severe performance regression in dataflow analysis (#1328)
* Maintenance
  - Fix test args for SuggestedFixesTests (#1324)
  - Stop passing -processorpath to CompilationTestHelper in NullAway tests (#1326)

Version 0.12.11
---------------

In this release, NullAway checks the requirement that JSpecify mode is only run on a compatible `javac` version /
configuration, and fails if it detects an incompatibility.
See <https://github.com/uber/NullAway/wiki/JSpecify-Support#supported-jdk-versions> for details.

* Use inference for generic call passed as receiver to instance method (#1293)
* Accept any annotation with simple name `Contract`, and change reporting of invalid contract annotations (#1295)
* Properly model AtomicReference.get() in JSpecify mode (#1298)
* Improve handling and error messages when using `this` inside an anonymous class (#1305)
* Generate astubx from JSON output of jdk-javac-plugin by @haewiful (#1243)
* Improve inference for generic method with void-returning lambda argument by @dhruv-agr (#1312)
* Use refined types from dataflow analysis in generic method inference (#1309)
* Fail if NullAway is run in JSpecify mode with an incompatible javac version / configuration (#1317)
* Jdk javac plugin: don't serialize info for classes / methods without annotations by @haewiful (#1316)
* Maintenance
  - [Cleanup] Refactor away unnecessary Predicate by @lazaroclapp (#1297)
  - Update to Error Prone 2.42.0 (#1299)
  - Update to Gradle 9.1.0 (#1302)
  - Test on JDK 25 (#1301)
  - Compile with JDK 25 (#1303)
  - Add CodeRabbit config (#1306)
  - Update Gradle command used for integration tests (#1311)
  - Disable CodeRabbit review status comments (#1313)
  - Gradle fixes for jar-infer-lib (#1314)
  - Enable building NullAway on JDK 25 (#1315)

Version 0.12.10
---------------

This release contains significant improvements to inference support for generic method calls in JSpecify mode (#1075).
We expect that many more valid calls will pass NullAway, but that some new bugs may have been introduced.  Please report
any issues that you see.  There is also a new flag, `-XepOpt:NullAway:WarnOnGenericInferenceFailure` to make NullAway
report a warning when inference fails, to help identify any issues.

* Improved inference for generic method calls (#1244)
* Suppress `CastToNonNull` warnings for `@NullUnmarked` method calls by @raccoonback (#1258)
* JSpecify: Fix crash when overriding with raw types (#1265)
* Better handle calls to super constructors and superclass methods in JSpecify mode (#1248)
* issue-1250 pattern matching for instanceof in switch case by @dhruv-agr (#1259)
* Account for annotations in extends / implements when computing view as supertype (#1266)
* Bug fix with type substitutions after inference (#1277)
* JSpecify: Improve error messages for type incompatibility at pseudo-assignments (#1279)
* Support java.util.Objects.toString() by @gulikoza (#1283)
* Record when generic method inference fails (#1280)
* issue 1275 - report unboxing warning for for-each loop by @dhruv-agr (#1281)
* Abstract iterating over invocation arguments (#1284)
* Invoke generic method inference in more places (#1286)
* Maintenance
  - Build Spring with snapshot build as a CI job (#1251)
  - Add more instance fields to `GenericsChecks` (#1256)
  - remove unneeded checkNotCall call (#1257)
  - Fail build on JDK 21 versions before 21.0.8 (#1261)
  - Clarify JDK version to use for best JSpecify support (#1269)
  - Simplified set of CI jobs (#1271)
  - Build: upgrade to Gradle 9 + AGP 8.7.2 (#1270)
  - Compile with JDK 24 (#1276)
  - Don't use deprecated `buildDir` by @mernst (#1278)

Version 0.12.9
---------------
* Add a case in our inference for generic method calls (#1240)
* Add library model for Apache Commons CollectionUtils.isNotEmpty, Amazon CollectionUtils.IsNullOrEmpty, and a couple Amazon StringUtils methods (#1242)
* Maintenance
  - Fix maven central link in RELEASING.md (#1237)
  - Update to Error Prone 2.41.0 (#1239)
  - Add tests for gh-1246 (#1247)
  - Test reading JSpecify annotations from bytecodes on JDK 21 (#1245)

Version 0.12.8
---------------
* Document interactions between Guava and JSpecify mode in README (#1208)
* JSpecify: handle nullness annotations from extends / inherits clauses (#1211)
* Allowing NewClassTree to be passed into getGenericParameterNullnessAtInvocation (#1210)
* Support @NullMarked on modules (#1216)
* Handle NewClassTree in compareGenericTypeParameterNullabilityForCall(#1212) (#1217)
* More flexible handling of AssertJ isNotNull methods (#1221)
* Support AssertJ hasSize() (#1229)
* Inference of generic method type arguments based on returns and parameter passing (#1226)
* Prototype implementation of javac plugin to serialize nullness annotations (#1225)
* Add AdditionalSuppressionNames configuration option (#1231)
* Updates to deploy releases to Central Portal (#1234)
* Fix to handling of case null (#1235)
* Maintenance
  - Update to Gradle 8.14 (#1213)
  - Update to Error Prone 2.39.0 (#1228)
  - Fix broken link to Eradicate in README.md (#1227)

Version 0.12.7
---------------
* Update to Checker Framework 3.49.2 (#1183)
* Don't check synchronized blocks within unannotated code (#1185)
* Test on JDK 24 (#1187)
* Fix multiple issues with NewClassTrees that have enclosing expressions (#1191)
* Ensure classes null-marked by library model detected in all places (#1197)
* JSpecify: handle varargs whose element type is a type variable (#1200)
* Update to Error Prone 2.38.0 (#1203)
* Optimization to annotation stripping in library model matching (#1204)
* Make arg position nullness array contents nullable (#1207)
* Properly handle method references to null-unmarked methods (#1205)

Version 0.12.6
---------------
* JSpecify: view type as super in generic method inference (#1177)
* Infer @Nullable type arguments for type variables from unmarked code (#1181)
* Convert android-jar.py to Python 3 (#1175)
* Suggest castToNonNull fix for unboxing error (#1182)

Version 0.12.5
---------------
* Add missing override to RestoreNullnessAnnotationsVisitor (#1154)
* Add more bailouts for raw types (#1153)
* Do unboxing check for invocation parameters even when calling a @NullUnmarked method (#1163)
* JSpecify: infer generic method type arguments for assignments (#1131)
* JSpecify: properly handle lambdas in anonymous inner classes (#1165)
* Support @MonotonicNonNull on static fields (#1166)
* Update to Error Prone 2.37.0 (#1169)
* Use proper name for constructors in JarInfer (#1167)
* Don't treat @ParametricNullness as @Nullable in JSpecify mode (#1174)

Version 0.12.4
---------------
* Better `@MonotonicNonNull` support (#1149)
* Add support for local variables for arrays. (#1146)
* Ignore Spring Framework 6.2 `@MockitoBean`, `@MockitoSpyBean` fields (#1147)
* JSpecify: preserve explicit nullability annotations on type variables when performing substitutions (#1143)
* Always acknowledge restrictive annotations in JSpecify mode (#1144)
* Fix printing of array types in JSpecify errors (#1145)
* Remove need to use JSpecify's @Nullable annotation (#1142)
* Handle calls to generic constructors in JSpecify mode (#1141)
* Properly handle conditional expression within parens as RHS of assignment (#1140)
* Skip checks involving wildcard generic type arguments (#1137)
* Update to Gradle 8.12.1 (#1133)

Version 0.12.3
---------------
* Remove InferredJARModelsHandler (#1079)
* Fix crash with annotation on enum (#1097)
* Handle case null in switch statements (#1100)
* Don't report errors for writes to @NullUnmarked fields (#1102)
* Support primitive static final fields as constant args in access paths (#1105)
* Fix issue with annotations in module-info.java files (#1109)
* Report error for @nullable synchronized block expression (#1106)
* Add support for parameter types with wildcards for JarInfer (#1107)
* Properly handle nested generics and multiple wildcard type args in JarInfer (#1114)
* Proper checking of vararg overrides with JSpecify annotations (#1116)
* Add flag to indicate only @NullMarked code should be checked (#1117)
* Add support for static fields in contracts (#1118)
* Maintenance
  - Fix comment positions (#1098)
  - [refactoring] Wrap calls to Types.subst and Types.memberType (#1115)
  - Build latest Caffeine on CI (#1111)

Version 0.12.2
---------------
* Fix reading of JSpecify @nullable annotations from varargs parameter in bytecode (#1089)
* Fix JarInfer handling of generic types (#1078)
* Fix another JSpecify mode crash involving raw types (#1086)
* Fix bugs in handling of valueOf calls for map keys (#1085)
* Suggest correct fix when array component of non-nullable array is made null. (#1087)
* Substitute type arguments when checking type parameter nullability at call site (#1070)
* Fix JarInfer parameter indexes for instance methods (#1071)
* JSpecify mode: initial support for generic methods (with explicit type arguments at calls) (#1053)
* Maintenance
  - Update to latest Error Prone and Error Prone Gradle plugin (#1064)
  - Refactor serialization adapter retrieval by version (#1066)
  - Remove fixes.tsv serialization from NullAway serialization service (#1063)
  - Enable javac -parameters flag (#1069)
  - Update to Gradle 8.11 (#1073)
  - Add test for issue 1035 (#1074)
  - remove use of deprecated Gradle API (#1076)
  - Update to Error Prone 2.36.0 (#1077)

Version 0.12.1
---------------
* Add library model for Apache Commons CollectionUtils.isNotEmpty (#932) (#1062)
* Handle records in targetTypeMatches (#1061)

Version 0.12.0
---------------
IMPORTANT:
* We now by default check/enforce that pure type-use annotations from JSpecify are written in the "right place" on array types, varargs types, and nested types. More
details can be found in the [wiki](https://github.com/uber/NullAway/wiki/JSpecify-Support).
We also expose `-XepOpt:NullAway:LegacyAnnotationLocations` flag to disable this new
behavior for now to ease the migration. We expect to remove this flag in a future version
of NullAway.
* We now support writing @EnsuresNonNullIf on methods to capture cases where a method conditionally ensures that a field is @NonNull. Thanks @mauricioaniche for the contributions!

(The changelog below contains all changes from version 0.11.2, since version 0.11.3
contains only one cherry-picked PR from master).

* Enforce Strict Interpretation Of Type Use Annotation Locations Outside of JSpecify mode (#1010)
* Update handling of annotations on varargs argument (#1025)
* Create basic unit tests for library model generation (#1031)
* Partial handling for restrictive annotations on varargs in unannotated code (#1029)
* Add missing source files in android-jarinfer-models-sdk modules (#1033)
* External Library Models: Adding support for @nullable Method parameters (#1006)
* JDK 23 support (#1034)
* Support @EnsuresNonNullIf (#1044)
* Update some Android astubx models (#1052)
* Remove unused or unneeded JarInfer flags (#1050)
* Enforce correct type-use annotation locations for nested types (#1045)
* Update Android SDK 31 astubx models (#1054)
* Fix bugs in reading varargs annotations from bytecodes (#1055)
* General maintenance:
  - Update to Gradle 8.10 (#1023)
  - Update to Gradle 8.10.1 (#1036)
  - Update to Error Prone 2.32.0 (#1037)
  - Typo fix in README.md (#1041)
  - Fix Gradle config instructions (#1039)
  - Update to v4 of setup-gradle GitHub action (#1043)
  - Add extra JVM args needed for JMH on recent JDK versions (#1049)
  - Use HTTP instead of SSH for cloning repo for JMH Benchmarks (#1056)
  - Various version updates (#1051)
  - Update to Checker Framework 3.48.0 (#1030)

Version 0.11.3
---------------
IMPORTANT: We have cherry-picked one PR in master since 0.11.2 for this release, it
does not contain all changes in master!

* Add missing source files in android-jarinfer-models-sdk modules (#1033)

Version 0.11.2
---------------
* JSpecify: add another bailout check for raw types (#1021)
* JSpecify: handle intersection type in one place (#1015)
* JSpecify: fix for crash with wildcard types (#1020)
* Maintenance:
  - Update to Error Prone 2.30.0 (#1017)
  - Add test for #1011 (#1018)

Version 0.11.1
---------------
* Fix issue 1008 (#1009)
* JSpecify: read upper bound annotations from bytecode and add tests (#1004)
* Fix crash with suggested suppressions in JSpecify mode (#1001)
* Update to JSpecify 1.0 and use JSpecify annotations in NullAway code (#1000)
* Expose @EnsuresNonNull and @RequiresNonNull in annotations package (#999)
* Don't report initializer warnings on @NullUnmarked constructors / methods (#997)
* Strip annotations from MethodSymbol strings (#993)
* JSpecify: fix crashes where declared parameter / return types were raw (#989)
* JSpecify: Handle @nullable elements for enhanced-for-loops on arrays (#986)
* Features/944 tidy stream nullability propagator (#985)
* Tests for loops over arrays (#982)
* Bug fixes for array subtyping at returns / parameter passing (#980)
* JSpecify: Handle @nonnull elements in @nullable content arrays (#963)
* Don't report @nullable type argument errors for unmarked classes (#958)
* External Library Models: Adding support for Nullable upper bounds of Generic Type parameters (#949)
* Refactoring / code cleanups:
  - Test on JDK 22 (#992)
  - Add test case for @nullable Void with override in JSpecify mode (#990)
  - Enable UnnecessaryFinal and PreferredInterfaceType EP checks (#991)
  - Add missing @test annotation (#988)
  - Fix typo in variable name (#987)
  - Remove AbstractConfig class (#974)
  - Fix Javadoc for MethodRef (#973)
  - Refactored data clumps with the help of LLMs (research project) (#960)
* Build / CI tooling maintenance:
  - Various cleanups enabled by bumping minimum Java and Error Prone versions (#962)
  - Disable publishing of snapshot builds from CI (#967)
  - Update Gradle action usage in CI workflow (#969)
  - Update Gradle config to always compile Java code using JDK 17 (#971)
  - Update JavaParser to 3.26.0 (#970)
  - Reenable JMH benchmarking in a safer manner (#975)
  - Updated JMH Benchmark Comment Action (#976)
  - Update to Gradle 8.8 (#981)
  - Update to Error Prone 2.28.0 (#984)
  - Update to Gradle 8.9 (#998)
  - Update to WALA 1.6.6 (#1003)

Version 0.11.0
---------------
IMPORTANT: Support for JDK 8 is dropped and NullAway now requires 2.14.0 or higher.

* Delete OptionalEmptinessHandler method that is no longer needed (#954)
* Refactor PreservedAnnotationTreeVisitor (#955)
* Update to Error Prone 2.27.1 (#957)
* JSpecify subtyping checks for arrays (#956)
* Bump to Checker Framework 3.43.0 (#959)
* Drop Java 8 support (#961)

Version 0.10.26
---------------
* External Library Models Integration (#922)
* Rename test classes (#951)
* Propagate more nullability info to lambdas known to be invoked synchronously (#952)

Version 0.10.25
---------------
* JSpecify: Handle @nullable assignments to @nonnull arrays (#929)
* Handle JDK 21 case operands in type refinement (#928)
* Track access paths of the form Foo.this.bar (#937)
* Add test for boolean contract with extra message argument (#945)
* Collectors.toMap handling for streams (#938)
* Handle methods that fail unconditionally in ContractHandler (#946)
* Build / CI tooling upgrades:
  - Update various dependencies (#939)

Version 0.10.24
---------------
* Add library model for Files.isDirectory (#913)
* JSpecify test case for generic methods (#918)
* Check dereference of qualifier expression in method reference (#920)
* JSpecify: skip checking when type is primitive (#924)
* Fix another JSpecify raw type issue (#925)
* Fix handling of references to methods of array types and type variables (#926)
* Build / CI / Documentation upgrades/fixes:
  - Fix lombok config example more correctly on README (#911)
  - Update to Gradle 8.6 (#914)
  - Update to Error Prone 2.25.0 (#916)
  - Add codecov token (#921)

Version 0.10.23
---------------
* Update for missing a couple possibly unsafe xml parser (#902)
* Add foojay-resolver-convention plugin (#905)
* JSpecify: Reason about nullability of reads from arrays (#875)
* Fix handling of static imports from subclasses (#904)
* Adding support for nullable type upper bounds considering Library models (#903)
* Support for extra Futures classes (#909)
* Build / CI tooling upgrades:
  - Bump various CI workflow versions (#906)

Version 0.10.22
---------------
IMPORTANT: The support for JDK 8 is deprecated in this release and will be removed in
    an upcoming release.

* Fix bug with implicit equals() methods in interfaces (#898)
* Fix crash with raw types in overrides in JSpecify mode (#899)
* Docs fix: Update instructions for Android and our sample app (#900)

Version 0.10.21
---------------
IMPORTANT: This release fixes a crash when running against <2.24.0 release of
    Error Prone (see #894) introduced in NullAway v0.10.20 and another crash related to
    Checker Framework (see #895) introduced in NullAway v0.10.19.

* Fix backwards-incompatible calls to ASTHelpers.hasDirectAnnotationWithSimpleName (#894)
* Downgrade to Checker Framework 3.40.0 (#895)

Version 0.10.20
---------------
* Fix JSpecify support on JDK 21 (#869)
* Build / CI tooling upgrades for NullAway itself:
  - Update to WALA 1.6.3 (#887)
  - Update to Error Prone 2.24.1 (#888)

Version 0.10.19
---------------
* Update to Checker Framework 3.41.0 (#873)
* Extend library models to mark fields as nullable (#878)
  - Main use case is NullAwayAnnotator
* Fix jarinfer cli output determinism (#884)
* Add support for AssertJ as() and describedAs() in AssertionHandler (#885)
* Support for JSpecify's 0.3.0 annotation [experimental]
  - JSpecify: In generics code, get rid of checks for ClassType (#863)
* Update some dependencies (#883)

Version 0.10.18
---------------
* Fix assertion check for structure of enhanced-for loop over a Map keySet (#868)

Version 0.10.17
---------------
* Fix bug with computing direct type use annotations on parameters (#864)
* Model Apache Flink's RichFunction.open as an @Initializer method (#862)
* Support for JSpecify's 0.3.0 annotation [experimental]
  - JSpecify: adding com.google.common to annotated packages in build.gradle (#857)
  - JSpecify: handling the return of a diamond operator anonymous object method caller (#858)
  - Create com.uber.nullaway.generics package (#855)
  - Clarifications and small fixes for checking JSpecify @Nullable annotation (#859)
  - Apply minor cleanups suggested by IntelliJ in generics code (#860)

Version 0.10.16
---------------
NOTE: Maven Central signing key rotated for this release following a revocation.

* Minor cleanup in AccessPathElement (#851)
* Support for JSpecify's 0.3.0 annotation [experimental]
  - JSpecify: handle return types of method references in Java Generics (#847)
  - JSpecify: handle Nullability for lambda expression parameters for Generic Types (#852)
  - JSpecify: Modify Array Type Use Annotation Syntax (#850)
  - JSpecify: handle Nullability for return types of lambda expressions for Generic Types (#854)
* Build / CI tooling for NullAway itself:
  - Update to Gradle 8.4 and Error Prone 2.23.0 (#849)

Version 0.10.15
---------------
* [IMPORTANT] Update minimum Error Prone version and Guava version (#843)
  NullAway now requires Error Prone 2.10.0 or later
* Add Spring mock/testing annotations to excluded field annotation list (#757)
* Update to Checker Framework 3.39.0 (#839) [Support for JDK 21 constructs]
* Support for JSpecify's 0.3.0 annotation [experimental]
  - Properly check generic method overriding in explicitly-typed anonymous classes (#808)
  - JSpecify: handle incorrect method parameter nullability for method reference (#845)
  - JSpecify: initial handling of generic enclosing types for inner classes (#837)
* Build / CI tooling for NullAway itself:
  - Update Gradle and a couple of plugin versions (#832)
  - Run recent JDK tests on JDK 21 (#834)
  - Fix which JDKs are installed on CI (#835)
  - Update to Error Prone 2.22.0 (#833)
  - Ignore code coverage for method executed non-deterministically in tests (#838 and #844)
  - Build NullAway with JSpecify mode enabled (#841)

Version 0.10.14
---------------
IMPORTANT: This version introduces EXPERIMENTAL JDK21 support.
* Bump Checker Framework dependency to 3.38.0 (#819)
  - Note: Not just an internal implementation change. Needed to support JDK 21!
* Treat parameter of generated Record.equals() methods as @Nullable (#825)
* Build / CI tooling for NullAway itself:
  - Fixes Codecov Report Expired error (#821)
  - Updated Readme.md with Codecov link (#823)
  - Remove ASM-related hack in build config (#824)
  - Run tests on JDK 21 (#826)

Version 0.10.13
---------------
* Allow library models to define custom stream classes (#807)
* Avoid suggesting castToNonNull fixes in certain cases (#799)
* Ensure castToNonNull insertion/removal suggested fixes do not remove comments (#815)
* Support for JSpecify's 0.3.0 annotation [experimental]
  - Generics checks for method overriding (#755)
  - Make GenericsChecks methods static (#805)
  - Add visitors for handling different types in generic type invariance check (#806)
* Build / CI tooling for NullAway itself:
  - Bump versions for some dependencies (#800)
  - Update to WALA 1.6.2 (#798)
  - Update to Error Prone 2.21.1 (#797)
  - Enable contract checking when building NullAway (#802)
  - Bump Error Prone Gradle Plugin version (#804)
  - Modify JMH Benchmark Workflow For Shellcheck (#813)
  - Bump gradle maven publish plugin from 0.21.0 to 0.25.3 (#810)
  - Use Spotless to enforce consistent formatting for Gradle build scripts (#809)
  - Remove unnecessary compile dependence for jar-infer-cli (#816)
  - Added Codecov to CI Pipeline (#820)

Version 0.10.12
---------------
Note: This is the first release built with Java 11. In particular, running
    JarInfer now requires a JDK 11 JVM. NullAway is still capable of analyzing JDK 8
    source/target projects, and should be compatible with the Error Prone JDK 9 javac
    just as the release before, but a JDK 11 javac is recommended.
* Update to WALA 1.6.1 and remove ability to build on JDK 8 (#777)
* Fix compatibility issue when building on JDK 17 but running on JDK 8 (#779)
* Fix JDK compatibility issue in LombokHandler (#795)
* Improve auto-fixing of unnecessary castToNonNull calls (#796)
* Support for JSpecify's 0.3.0 annotation [experimental]
  - JSpecify: avoid crashes when encountering raw types (#792)
  - Fix off-by-one error in JSpecify checking of parameter passing (#793)
* Build / CI tooling for NullAway itself:
  - Fix Publish Snapshot CI job (#774)
  - Add step to create release on GitHub (#775)
  - Build the Android sample app on JDK 17 (#776)
  - Update to Error Prone 2.20.0 (#772)
  - Add tasks to run JDK 8 tests on JDK 11+ (#778)
  - Switch to Spotless for formatting Java code (#780)
  - Added GCP JMH Benchmark Workflow (#770)
  - Set concurrency for JMH benchmarking workflow (#784)
  - Disable daemon when running benchmarks (#786)
  - Update to Gradle 8.2.1 (#781)

Version 0.10.11
---------------
* NULL_LITERAL expressions may always be null (#749)
* Fix error in Lombok generated code for @Nullable @Builder.Default (#765)
* Support for specific libraries/APIs:
  - Added support for Apache Validate (#769)
  - Introduce FluentFutureHandler as a workaround for Guava FluentFuture (#771)
* Internal code refactorings:
  - [Refactor] Pass resolved Symbols into Handler methods (#729)
  - Prepare for Nullable ASTHelpers.getSymbol (#733)
  - Refactor: streamline mayBeNullExpr flow (#753)
  - Refactor LibraryModelsHandler.onOverrideMayBeNullExpr (#754)
  - Refactor simple onOverrideMayBeNullExpr handlers (#747)
* Support for JSpecify's 0.3.0 annotation [experimental]
  - JSpecify generics checks for conditional expressions (#739)
  - Generics checks for parameter passing (#746)
  - Clearer printing of types in errors related to generics (#758)
* NullAwayInfer/Annotator data serialization support [experimental]
  - Update path serialization for class files (#752)
* Build / CI tooling for NullAway itself:
  - Update to Gradle 8.0.2 (#743)
  - Fix CI on Windows (#759)
  - Upgrade to Error Prone 2.19.1 (#763)
  - Upgrade maven publish plugin to 0.21.0 (#773)

Version 0.10.10
---------------
* Add command line option to skip specific library models. (#741)
* Support for specific libraries/APIs:
  - Model Map.getOrDefault (#724)
  - Model Class.cast (#731)
  - Model Class.isInstance (#732)
* Internal code refactorings:
  - Refactor code to use Map.getOrDefault where possible (#727)
  - Break loops when result can no longer change (#728)
* Support for JSpecify's 0.3.0 annotation [experimental]
  - JSpecify: initial checks for generic type compatibility at assignments (#715)
  - Add JSpecify checking for return statements (#734)
* NullAwayInfer/Annotator data serialization support [experimental]
  - Refactoring in symbol serialization (#736)
  - Refactoring tabSeparatedToString logic to prepare for serialization version 3 (#738)
  - Update method serialization to exclude type use annotations and type arguments (#735)
* Docs fix: -XepExcludedPaths was added in 2.1.3, not 2.13 (#744)

Version 0.10.9
--------------
* Add support for external init annotations in constructors (#725)
* Ignore incompatibly annotated var args from Kotlin code. (#721)
* Support for specific libraries/APIs:
  - Add Throwable.getCause and getLocalizedMessage() library models (#717)
  - Support more test assertions in OptionalEmptinessHandler (#718)
  - Support isInstanceOf(...) as implying non-null in assertion libraries (#726)
* [Refactor] Avoid redundant Map lookups (#722)
* Build / CI tooling for NullAway itself:
  - Update to Error Prone 2.18.0 (#707)

Version 0.10.8
--------------
* Don't do checks for type casts and parameterized trees in unannotated code (#712)
* Add an initial `nullaway:nullaway-annotations` artifact. (#709)
  - Contains only an implementation of `@Initializer` for now.
* NullAwayInfer/Annotator data serialization support [experimental]
  - Update region selection for initialization errors. (#713)
  - Update path serialization for reported errors and fixes. (#714)
* Build / CI tooling for NullAway itself:
  - Turn up various Error Prone checks (#710)

Version 0.10.7
--------------
(Bug fix release)
* Resolve regression for type annotations directly on inner types. (#706)

Version 0.10.6
--------------
* Handle BITWISE_COMPLEMENT operator (#696)
* Add support for AssertJ (#698)
* Fix logic for @Nullable annotation on type parameter (#702)
* Preserve nullness checks in final fields when propagating nullness into inner contexts (#703)
* NullAwayInfer/Annotator data serialization support [experimental]
  - Add source offset and path to reported errors in error serialization. (#704)
* Build / CI tooling for NullAway itself:
  - [Jspecify] Update test dep to final JSpecify 0.3.0 release (#700)
     = Intermediate PRs: 0.3.0-alpha-3 (#692), 0.3-alpha2 (#691)
  - Update to Gradle 7.6 (#690)


Version 0.10.5
--------------
* Report more unboxing errors in a single compilation (#686)
* Remove AccessPath.getAccessPathForNodeNoMapGet (#687)
* NullAwayInfer/Annotator data serialization support [experimental]
  - Fix Serialization: Split field initialization region into smaller regions (#658)
  - Add serialization format version to fix serialization output (#688)
  - Fix serialization field region computation bug fix (#689)
* EXPERIMENTAL support for JSpecify's 0.3.0 annotations
  - [Jspecify] Update tests to JSpecify 0.3.0-alpha-1 (#673)
  - [Jspecify] Add checks for proper JSpecify generic type instantiations (#680)
  - (Note: Annotation support for generics is not complete/useful just yet)

Version 0.10.4
--------------
(Bug fix release)
* Fix LibraryModels recording of dataflow nullness for Map APs (#685)
* Proper checking of unboxing in binary trees (#684)
* Build / CI tooling for NullAway itself:
  - Bump dependency versions in GitHub Actions config (#683)

Version 0.10.3
--------------
* Report an error when casting @Nullable expression to primitive type (#663)
* Fix an NPE in the optional emptiness handler (#678)
* Add support for boolean constraints (about nullness) in Contract annotations (#669)
* Support for specific libraries/APIs:
  - PreconditionsHandler reflects Guava Preconditions exception types (#668)
  - Handle Guava Verify functions (#682)
* Dependency Updates:
  - checkerframework 3.26.0 (#671)
* Build / CI tooling for NullAway itself:
  - Build and test against Error Prone 2.15.0 (#665)
  - Bump Error Prone and EP plugin to 2.16 (#675)

Version 0.10.2
--------------
* Make AbstractConfig collection fields explicity Immutable (#601)
* NullAwayInfer/Annotator data serialization support [experimental]
  - Fix crash in fixserialization when ClassSymbol.sourcefile is null (#656)

Version 0.10.1
--------------
This is a bug-fixing release for a crash introduced in 0.10.1 on type.class
(for primitive type = boolean/int/void/etc.).
* Fix crash when querying null-markedness of primitive.class expressions (#654)
* Fix for querying for generated code w/ primitive.class expressions. (#655)

Version 0.10.0
--------------
* Switch parameter overriding handler to use Nullness[] (#648) [performance opt!]
* EXPERIMENTAL support for JSpecify's 0.3.0 @NullMarked and @NullUnmarked semantics
  - [JSpecify] Support @NullMarked on methods. (#644)
  - [JSpecify] Support @NullUnmarked. (#651)
  - Allow AcknowledgeRestrictiveAnnotations to work on fields (#652)
* Dependency Updates:
  - Update to WALA 1.5.8 (#650)
* Build / CI tooling for NullAway itself:
  - Update to Gradle 7.5.1 (#647)
  - Add Gradle versions plugin and update some "safe" dependencies (#649)

Version 0.9.10
--------------
* Improved support for library models on annotated code:
  - Make library models override annotations by default. (#636)
  - Generalize handler APIs for argument nullability on (un-)annotated code (#639)
    - [Follow-up] Optimizations for parameter nullness handler / overriding (#646)
  - Generalize handler APIs for return nullability on (un-)annotated code (#641)
* Support for specific libraries/APIs:
  - Add library model for Guava's Closer.register (#632)
  - Support for Map.computeIfAbsent(...) (#640)
* NullAwayInfer/Annotator data serialization support [experimental]
  - Augment error serializarion info (#643)
* Dependency Updates:
  - Update to Checker Framework 3.24.0 (#631)
* Fix javadoc and CONTRIBUTING.md typos (#642)

Version 0.9.9
-------------
* Fix handling of empty contract arguments (#616)
* Fix inconsistent treament of generated code in RestrictiveAnnotationHandler (#618)
* Allow Library Models to override annotations. (#624)
* Allow tracking field accesses outside the this instance and static fields (#625)
* Add Guava 31+ support by treating @ParametricNullness as @nullable (#629)
* Refactoring:
  - Clean up: Remove method parameter protection analysis (#622)
  - Clean up: Remove nullable annotation configuration in fix serialization. (#621)
* Build / CI tooling for NullAway itself:
  - Add a microbenchmark for type inference / dataflow (#617)

Version 0.9.8
-------------
* Fix false positive involving type parameter @Nullable annotations (#609)
* Add config option to register custom @Generated annotations. (#600)
* Treat Void formal arguments as @Nullable (#613)
* Generalize support for castToNonNull methods using library models (#614)
* Support for specific libraries/APIs:
  - Support for Preconditions.checkArgument (#608)
  - Model for com.google.api.client.util.Strings.isNullOrEmpty (#605)
* Refactoring:
  - Cleanups to AccessPath representation and implementation (#603)
  - Clean-up: Remove unused fix suggestion code. (#615)
* Dependency Updates:
  - Update to Checker Framework 3.22.2 (#610)
* Build / CI tooling for NullAway itself:
  - Add NullAway 0.9.7 as a JMH benchmark (#602)
  - Update to Error Prone 2.14.0 (#606)

Version 0.9.7
-------------
* Allow zero-argument static method calls to be the root of an access path (#596)
* Support for specific libraries/APIs
  - Add support for Optional.isEmpty() (#590)
  - Model System.console() as returning @nullable (#591)
* JDK 17+ support improvements
  - Add a test of binding patterns (#583)
* JSpecify support:
  - Move JSpecify tests to correct package (#587)
* NullAwayInfer/Annotator data serialization support [experimental]
  - Fixes line breaks and tabs in serializing errors. (#584)
  - Using flatNames for LocalType/anon. classes in fix serialization (#592)
  - Fixes to computing class and method info for error serialization (#599)
* Dependency updates
  - [JarInfer] Update Apache Commons IO dependency. (#582)
  - Update to Checker Framework 3.21.3 (#564)
* Build / CI tooling for NullAway itself:
  - NullAway now builds with NullAway (#560)
  - Switch to using gradle-build-action (#581)
  - Compile and test against Error Prone 2.12.0 (#585)
  - Enabled a few more EP checks on our code (#586)
    (Note: the `Void` related portion of this changes was reverted)
  - Update to Gradle 7.4.2 (#589)
  - Update to Error Prone 2.13.1 and latest Lombok (#588)

Version 0.9.6
-------------
* Initial support for JSpecify's @NullMarked annotation (#493)
  - Fix bug in handling of TreatGeneratedAsUnannotated (#580)
    (Note: this bug is not in any released NullAway version, but was temporarily
     introduced to the main/master branch by #493)
* Improved tracking of map nullness
  - Improve nullness tracking of map calls in the presence of type casts (#537)
  - Reason about iterating over a map's key set using an enhanced for loop (#554)
  - Reason about key set iteration for subtypes of Map (#559)
  - Add support for Map.putIfAbsent. (#568)
* Add support for data serialization for Nullaway data for UCR's NullAwayAnnotator
  - Serialization of Type Change Suggestions for Type Violations (#517)
  - Measurement of Method protection against nullability of arguments (#575)
  - Enhanced Serialization Test Infrastructure (#579)
  - Field initialization serialization (#576)
* Build / CI tooling for NullAway itself:
  - Enable parallel builds (#549) (#555)
  - Add dependence from coveralls task to codeCoverageReport (#552)
  - Switch to temurin on CI (#553)
  - Separating NullAwayTests into smaller files (#550)
  - Require braces for all conditionals and loops (#556)
  - Enable build cache (#562)
  - Fix JarInfer integration test on Java 11 (#529)
  - Get Android sample apps building on JDK 11 (#531)
  - Limit metaspace size (#563)
  - Update CI jobs (#565)
  - Set epApiVersion for jacoco coverage reporting (#566)
  - Compile and test against Error Prone 2.11.0 (#567)
  - Fix EP version for jacoco coverage step (#571)
  - Update to latest Google Java Format (#572)

Version 0.9.5
-------------
* JDK17 support improvements:
  - Fix crash with switch expression as a lambda body (#543, follow up: #545)
  - Better fix for crash on member selects inside module-info.java (#544)
* Bump Guava dependency to 24.1.1 (#536)
* Build / CI tooling for NullAway itself:
  - Bump AutoValue and AutoService versions (#538)
  - Add task to run NullAway on itself (#542)
  - Add test case for unsound map reassignment handling (#541)

Version 0.9.4
-------------
* Fix crash with fully-qualified names in module-info.java import (#534)

Version 0.9.3
-------------
IMPORTANT: This version introduces EXPERIMENTAL JDK17 support.
  There is a known crash on lambdas with switch expressions as body
  (see #524). Best current workaround is to
  `@SuppressWarnings("NullAway")` on the enclosing method
* Improve reporting of multiple parameter errors on a single method call (#503)
* Support compile-time constant field args in method Access Paths (#504)
* Add basic library support for grpc Metadata through GrpcHandler (#505)
* Fix soundness bug with dereference of ternary expressions (#516)
* Add support for switch expressions (#520) [JDK 17]
* Allow setting custom Nullable Annotation via Error Prone CLI flags (#522)
* Add JarInfer models for Android SDK 31 (Android 12) (#532)
* Build / CI tooling for NullAway itself:
  - Prevent JMH tests from running on pre-v11 JDKs (#492)
  - Bump to Error Prone 2.8.1 (#494), 2.9.0 (#497), and 2.10.0 (#507)
  - Docs: Fix a broken link in README.md (#495)
  - Update to Gradle 7.2 (#496), 7.3.1 (#509), and 7.3.3 (#530)
  - Add Autodispose benchmark (#498)
  - Bump jmh plugin to 0.6.6 (#500)
  - Bump to Checker dataflow 3.20.0 (#510)
  - CI tests for JDK 17 (#512)
  - Some fixes to GitHub Actions config (#514)
  - Make jar-infer-lib tests pass on JDK 11 (#523)
  - Extra tests for all DummyOptionsConfig's methods (#525)
  - Pull jmh Gradle plugin version to top level (#526)
  - Add tests for JDK 16+ records (#527)
  - Support for Coveralls on multiple modules (#521)
  - Changes to avoid re-running Gradle tasks unnecessarily (#528)

Version 0.9.2
-------------
* Allow specifying custom names for Contract annotations (#476)
* Use shaded Checker Framework dataflow artifact made for NullAway (#485)
* Bump Checker dataflow to 3.16.0 (#490)
* Library Models:
  - Add library model for java.nio.file.Path.getParent() (#464)
  - Default models support for Spring's Autowired (#477)
  - Models for `Objects.requireNonNull()` with `Supplier` (#483)
* Build / CI tooling for NullAway itself:
  - Small Gradle build cleanup (#469)
  - Allow Error Prone API version to be configured via a property (#470)
  - Also test NullAway on Error Prone 2.6.0 (#471)
  - Check our code with Error Prone 2.6.0 (#472) [temporary, see below]
  - Check code with Error Prone 2.7.1 (#480)
  - Update to Gradle 7.0.2 (#481) then 7.1 (#486)
  - Add a jmh module for benchmarking (#487, #489)
  - Test on CI with Error Prone 2.8.0 (#491)

Version 0.9.1
--------------
* Add baseline support for (Java 15) records (#377)
* Multiple build tooling fixed:
  - Update Gradle to 6.8.3 (#451)
  - Gradle: switch to java-library plugin where possible (#455)
  - Switch from mvn-push script to gradle-maven-publish-plugin (#457)
  - Fix publication of fat jar for jar-infer-cli. (#461)
* Add JarInfer models for Android 11 (SDK 30) (#460)

Version 0.9.0
--------------
* IMPORTANT: Error Prone minimum version moved to 2.4.0 (#447)
  - This allows compatibility with Error Prone 2.5.1 by
    moving to updated APIs.
  - Remove Checker Framework shadow config from nullaway module (#449)
* `@Contract` annotations are now checked (#312) (#428) (#450)
* Add support for @RequiresNonnull/@EnsuresNonnull annotations (#423)
* [Fix] Handle WideningConversionNode in Map key specifiers (#415)
* [Fix] Try to handle lombok.Builder without crashing. (#414)
* [Fix] Ignore library models return nullability on first-party code (#446)
* Update to Checker Dataflow dependency to 3.6.0 (#416)
* Library Models:
  - Add library model for TextView.getLayout() (#418)
  - Add library model for Service.onStartCommand (#419)
  - Models for common Spring/Spark/Apache utility classes (#436)
  - Add support for jakarta.inject-api (#439)
* Build / CI tooling for NullAway itself:
  - Update to Gradle 6.6.1 (#420)
  - Switch CI to GitHub Actions (#440) (#442) (#450)

Version 0.8.0
--------------
* Improve suppression of subcheckers, using full AST path (#392)
* Support null implies false library models (#394)
* Make `@ChecksForNull` an alias for `@Nullable` (#397)
* Fix: android-jar.py's exit code. (#399)
* Upgrade Error Prone dependencies to 2.4.0. (#400)
  - And fix detected issues (#403, #404)
* Allow library models of the form null param -> null return (#407)
* Make excluded class annotations work on nested classes (#412)
* Improved Map handling: Strings and integers. (#413)
* Also `-SNAPSHOT` builds are being published correctly again (#409)
* New android-jarinfer-models-sdk29 artifact for Android 10

Version 0.7.10
--------------
* Add Java 8 streams nullness-propagation support (#371)
* Give line numbers for uninitialized fields when reporting error on an initializer (#380)
* Include outer$inner class name when reporting field init errors (#375)
* Update to Gradle 6.1.1 (#381)
* Add @MonotonicNonNull as lazy initialization annotation. (#383)
* Add default library model for CompilationUnitTree.getPackageName() (#384)
* Improve matching of native Map methods (#390)
  - Fixes an IndexOutOfBoundsException checker crash

Version 0.7.9
-------------
* Multiple dependency upgrades
  - Gradle to 5.6.2. (#362)
  - WALA to 1.5.4 (#337)
  - Checker Dataflow to 3.0.0 (#369)
* Added OPTIONAL_CONTENT synthetic field to track Optional  emptiness (#364)
  - With this, `-XepOpt:NullAway:CheckOptionalEmptiness` should be
    ready for use.
* Handle Nullchk operator (#368)

Version 0.7.8
-------------
* Added NullAway.Optional suppression (#359)
* [JarInfer] Ignore non-public classes when inferring annotations. (#360)

Version 0.7.7
-------------
* [Optionals] Support Optional isPresent call in assertThat (#349)
* Preconditions checkNotNull support, added missing cases. (#355)
* [JarInfer] Use Android Nullable/NonNull annotations for AARs (not javax) (#357)

Version 0.7.6
-------------
* Library models for guava's AsyncFunction (#328)
* Annotate StringUtils.isBlank() of org.apache.commons (lang & lang3) (#330)
* Adding support for Aar-to-aar transformation (#334)
* Add support for @RecentlyNullable and @RecentlyNonNull (#335)
* Update to Gradle 5.5.1 (#336)
* Don't compute frames on bytecode writting in JarInfer (#338)
* Use exact jar output path when possible in JarInfer (#339)
* Avoid adding redundant annotations during bytecode rewriting in JarInfer (#341)
* Handle cases when there are no annotations on methods or parameters in JarInfer (#342)
* Fix #333 Nullaway init suppression issue (#343)
* Add option to JarInfer to deal with signed jars (#345)
* Fix #344 onActivityCreated known initializer (#346)
* Skip read-before-init analysis for assert statements (#348)

Version 0.7.5
------------
* Allow models to override @nullable on third-party functional interfaces (#326)
  - Defines Guava's Function and Predicate as @NonNull->@NonNull
    by default.

Version 0.7.4
-------------
* Add support for Jar to Jar transformation to JarInfer (#316)
* Refactor the driver and annotation summary type in JarInfer (#317)
* Minor refactor and cleanup in JarInfer-lib (#319)
* Different approach for param analysis (#320)
* Fix @NullableDecl support (#324)
* Treat methods of final classes as final for initialization. (#325)

Version 0.7.3
-------------
* Optional support for assertThat(...).isNotNull() statements (#304)
* Fix NPE in AccessPathElement.toString() (#306)
* Add tests for optional emptiness support with Rx (#308)
* Support for assertThat in JUnit and Hamcrest. (#310)
* Add support for CoreMatchers and core.IsNull in hamcrest. (#311)
* Make class-level caches for InferredJARModelsHandler instance fields. (#315)

Version 0.7.2
-------------
* Install GJF hook using a gradle task, rather than a gradlew hack (#298).
* Nullable switch expression support (#300).
* Upgrade to Error Prone 2.3.3 (#295).
Update Gradle, Error Prone plugin, and Android Gradle Plugin (#294).
Add support for UNSIGNED_RIGHT_SHIFT (#303).

Version 0.7.1
--------------
* Remove warning about @nullable var args (#296).

Version 0.7.0
--------------
* Added Optional emptiness handler (#278).
  `-XepOpt:NullAway:CheckOptionalEmptiness=true` to enable (experimental) support for `Optional` emptiness.
* Improved (partial but sound-er) varargs support (#291).
* Refactor for ErrorMessage class use (#284).
* Custom path to Optional class for Optional emptiness handler (#288).
* Add support for methods taking literal constant args in Access Paths. (#285).

Version 0.6.6
---------------
This only adds a minor library fix supporting Guava's Preconditions.checkNotNull with an error message
argument (#283)

Version 0.6.5
---------------
* Various fixes for generating @SuppressWarnings (#271)
* Improved error message now doesn't tell users to report NullAway config errors to Error Prone  (#273)
* Adding support for Activity and Fragment coming from the support libraries (#275)
* Library models fixes (#277)
* Add Fragment.onViewCreated as a known initializer. (#279)

Version 0.6.4
---------------
* Initial support for JDK 11 (#263).  Core NullAway should be working, but JarInfer does not yet work.
* Disable JarInfer handler by default (#261).  `-XepOpt:NullAway:JarInferEnabled=true` is now required to enable the JarInfer handler.
* Add models for Apache StringUtils isEmpty methods (#264)
* Optimize library model lookups to reduce overhead (#265)

Version 0.6.3
-------------
* Fix handling of enhanced for loops (#256)

Version 0.6.2
-------------
* Handle lambda override with AcknowledgeRestrictiveAnnotations (#255)
* Handle interaction between AcknowledgeRestrictiveAnnotations and TreatGeneratedAsUnannotated (#254)

Version 0.6.1
-------------
* Enable excluded class annotations to (mostly) work on inner classes (#239)
* Assertion of not equal to null updates the access path (#240)
* Update Gradle examples in README (#244)
* Change how jarinfer finds astubx model jars. (#243)
* Update to Error Prone 2.3.2 (#242)
* Update net.ltgt.errorprone to 0.6, and build updates ((#248)
* Restrictive annotated method overriding (#249)
   Note: This can require significant annotation changes if
   `-XepOpt:NullAway:AcknowledgeRestrictiveAnnotations=true` is set.
   Not a new minor version, since that option is false by default.
* Fix error on checking the initTree2PrevFieldInit cache. (#252)
* Add support for renamed android.support packages in models. (#253)

Version 0.6.0
-------------
* Add support for marking library parameters as explicitly @Nullable (#228)
* De-genericize NullnessStore (#231)
* Bump Checker Framework to 2.5.5 (#233)
* Pass nullability info on enclosing locals into dataflow analysis for
  lambdas and anonymous / local classes (#235)

Version 0.5.6
-------------
* Add coverage measurement through coveralls. (#224)
* Fix empty comment added when AutoFixSuppressionComment is not set. (#225)
* Make JarInfer generated jars fully deterministic by removing timestamps. (#227)

Version 0.5.5
-------------
* Allow for custom Error URLS (#220)
* Fix crash with native methods invoked from initializer (#222)

Version 0.5.4
-------------
* Add AutoFixSuppressionComment flag. (#213)
* [JarInfer] Write to/load from separate astubx model jars (#214)
* Update readme and tooling versions (#217)
* Update to Error Prone 2.3.1 and centralize Java compiler flags (#218)
* [JarInfer] Handler for @Nullable return value annotations (#216)

Version 0.5.3
-------------
* JarInfer: Third-party bytecode analysis (MVP version) (#199)
* Handle @NotNull in hasNonNullAnnotation. (#204)
* Handler for separate Android models jar (#206)
* fix: zip entry size error (#207)
* Small test for restrictive annotations and generics. (#209)
* Create android-jarinfer-models-sdk28 and fix release scripts. (#210)
* JarInfer checks for null tested parameters #211

Note: This is the first release to include jar-infer-cli, jar-infer-lib, and
android-jarinfer-models-sdk28 artifacts

Version 0.5.2
-------------
* Fix NPE in Thrift handler on complex receiver expressions (#195)
* Add ExcludedFieldAnnotations unit tests. (#192)
* Various crash fixes (#196)
* Fix @NonNull argument detection in RestrictiveAnnotationHandler. (#198)

Version 0.5.1
-------------
* Various fixes for AcknowledgeRestrictiveAnnotations (#194)

Version 0.5.0
-------------
* Breaking change: Warn when castToNonNull method is not passed @NonNull (#191)
* Add -XepOpt:NullAway:AcknowledgeRestrictiveAnnotations config flag. (#189)
  - WARNING: This feature is broken in this release, fixed on 0.5.1
* Add support for LEFT_SHIFT and RIGHT_SHIFT (#188)
* Remove a suppression from a test that doesn't need it. (#183)
* Support Objects.isNull (#179)

Version 0.4.7
-------------
* Clean up some unnecessary state (#168)
* Properly read type use annotations when code is present as a class file (#172)
* Fix NPE inside NullAway when initializer methods use try-with-resources (#177)

Version 0.4.6
-------------
* Fix a couple of Thrift issues (#164)
* Don't report initialization warnings on fields for @ExternalInit classes with
  no initializer methods (#166)

Version 0.4.5
-------------
* Fix bug with handling Thrift `TBase.isSet()` calls (#161)

Version 0.4.4
-------------
* add UnannotatedClasses option (#160)

Version 0.4.3
-------------
* properly handle compound assignments (#157)
* handle unboxing of array index expression (#158)

Version 0.4.2
-------------
* Upgrade Checker Framework dependency to upstream version 2.5.0 (#150)
* Don't crash on field initialization inside an enum (#146)
* Properly find super constructor for anonymous classes (#147)
* Add a Handler for supporting isSetXXXX() methods in Thrift-generated code (#148)
* Use `@SuppressWarnings` as autofix in a couple more places (#149)

Version 0.4.1
-------------
* Initial RxNullabilityPropagator support for method
  references. (#141)

Version 0.4.0
-------------
* Support for checking uses of method references (#139, #140).  Note
  that this may lead to new NullAway warnings being reported for code
  that previously passed.
* Add support for `Observable.doOnNext` to RxNullabilityPropagator
  (#137)

Version 0.3.7
-------------
* Small bug fix in `@Contract` support (#136)

Version 0.3.6
-------------
* Support for a subset of JetBrains `@Contract` annotations (#129)
* Built-in support for JUnit 4/5 assertNotNull, Objects.requireNonNull
* Fix crash when using try-with-resource with an empty try block. (#135)

Version 0.3.5
-------------
* Support for treating `@Generated`-annotated classes as unannotated (#127)

Version 0.3.4
-------------
* Support for classes with external initialization (#124)

Version 0.3.3
-------------
* Made dependence on Guava explicit (#120)
* Significantly improved handling of try/finally (#123)

Version 0.3.2
-------------
* Just fixed a Gradle configuration problem

Version 0.3.1 (never made it to Maven Central)
-------------
* Bug fixes (#107, #108, #110, #112)

Version 0.3.0
-------------
* Update library models to require full method signatures rather than
  just method names (#90).  This is an API-breaking change; if you've
  written your own library models, they will need to be updated.
* Support @BeforeEach and @BeforeAll as initializer annotations, and
  @Inject and @LazyInit as excluded field annotations. (#81)
* Support Checker Framework's @NullableDecl annotation (#84)
* Add models for java.util.Deque methods (#86)
* Add model for WebView.getUrl() (#91)

Version 0.2.2
-------------
* minor fixes (#69, #71)

Version 0.2.1
-------------
* Fix bug with accesses of fields from unannotated packages (#67)
* Add models for ArrayDeque (#68)

Version 0.2.0
-------------
* New feature: NullAway now does some checking that `@NonNull` fields
  are not used before the are initialized (#58, #63).  Updating to
  0.2.0 may cause "read before initialized" problems to be detected in
  code that was NullAway-clean before.
* Model `Throwable.getMessage()` as returning `@Nullable`, matching
  the spec.  This may also cause new warnings in code that was
  previously NullAway-clean.

Version 0.1.8
-------------
* Make NullAway's Error Prone dependence compileOnly (#50).  This could help reduce size of annotation processor paths, speeding build times.
* Handle AND, OR, XOR expressions getting autoboxed (#55)
* Handle @Nullable type use annotations (#56)

Version 0.1.7
-------------
* -XepOpt:NullAway:ExcludedClasses accepts package prefixes. (#38)
* Handle unary minus and unary plus (#40)
* Handle prefix increment / decrement (#43)
* add check for unannotated packages when excluding a class (#46)

Version 0.1.6
-------------

* We now check static fields and initializer blocks (#34)
* Fix for lambdas where the functional interface method had `void` return type (#37)

Version 0.1.5
-------------
* Add finer grained suppressions and auto-fixes (#31).  You can
  suppress initialization errors specifically now with
  `@SuppressWarnings("NullAway.Init")`
* Fix performance issue with lambdas (#29)
* Add lambda support to the RxNullabilityPropagator handler. (#12)

Version 0.1.4
-------------
* Another lambda fix (#23)

Version 0.1.3
-------------
* Fixes for lambdas (#13, #17)

Version 0.1.2
-------------

* Downgrade Checker Framework due to crash (#7)
* More modeling of Rx operators (#8)

Version 0.1.1
-------------

* Update Checker Framework dependence to pick up bug fix (#4)


Version 0.1.0
-------------

* Initial release
