package com.actreflect.arch;

import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * 依赖方向锁死：domain 不认 adapter/app，app 不认 adapter，
 * shared 不认任何模块，模块之间只允许 review 依赖别人。
 * 这些规则现在只有 goal 一个模块，等 body/decision 长出来才真正开始咬人。
 */
@AnalyzeClasses(packages = "com.actreflect")
class ModuleBoundaryTest {

    @ArchTest
    static final ArchRule domain_does_not_know_the_outside =
            noClasses().that().resideInAPackage("..domain..")
                    .should().dependOnClassesThat().resideInAnyPackage("..app..", "..adapter..");

    @ArchTest
    static final ArchRule app_does_not_know_adapters =
            noClasses().that().resideInAPackage("..app..")
                    .should().dependOnClassesThat().resideInAPackage("..adapter..");

    @ArchTest
    static final ArchRule shared_depends_on_nobody =
            noClasses().that().resideInAPackage("com.actreflect.shared..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "com.actreflect.goal..",
                            "com.actreflect.body..",
                            "com.actreflect.decision..",
                            "com.actreflect.review..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule goal_does_not_reach_into_other_modules =
            noClasses().that().resideInAPackage("com.actreflect.goal..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "com.actreflect.body..",
                            "com.actreflect.decision..",
                            "com.actreflect.review..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule body_does_not_reach_into_other_modules =
            noClasses().that().resideInAPackage("com.actreflect.body..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "com.actreflect.goal..",
                            "com.actreflect.decision..",
                            "com.actreflect.review..")
                    .allowEmptyShould(true);

    @ArchTest
    static final ArchRule decision_does_not_reach_into_other_modules =
            noClasses().that().resideInAPackage("com.actreflect.decision..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            "com.actreflect.goal..",
                            "com.actreflect.body..",
                            "com.actreflect.review..")
                    .allowEmptyShould(true);
}
