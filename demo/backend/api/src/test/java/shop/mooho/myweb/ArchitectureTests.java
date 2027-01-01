package shop.mooho.myweb;

import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

@AnalyzeClasses(packages = "shop.mooho.myweb", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTests {
    @ArchTest static final ArchRule pureContracts = noClasses()
        .that().resideInAnyPackage("..contracts..", "..common..")
        .should().dependOnClassesThat().resideInAnyPackage("org.springframework..", "io.minio..", "jakarta..");
    @ArchTest static final ArchRule implementationDoesNotKnowHttp = noClasses()
        .that().resideInAnyPackage("..identity..", "..board..", "..attachment..", "..notification..", "..storage..")
        .should().dependOnClassesThat().resideInAnyPackage("..api..");
    @ArchTest static final ArchRule boardUsesFileContract = noClasses()
        .that().resideInAPackage("..board..")
        .should().dependOnClassesThat().resideInAnyPackage("shop.mooho.myweb.attachment..", "shop.mooho.myweb.notification..", "shop.mooho.myweb.identity..", "shop.mooho.myweb.storage..");
    @ArchTest static final ArchRule featuresUseNotificationContract = noClasses()
        .that().resideInAnyPackage("..identity..", "..attachment..")
        .should().dependOnClassesThat().resideInAnyPackage("shop.mooho.myweb.notification..", "shop.mooho.myweb.storage..", "shop.mooho.myweb.board..");
    @ArchTest static final ArchRule noPackageCycles = slices()
        .matching("shop.mooho.myweb.(*)..").should().beFreeOfCycles();
}
