import com.github.jk1.license.filter.SpdxLicenseBundleNormalizer
import com.github.jk1.license.render.XmlReportRenderer
import org.gradle.api.tasks.testing.logging.TestExceptionFormat
import org.gradle.api.tasks.testing.logging.TestLogEvent

plugins {
  java
  id("org.springframework.boot") version "4.2.0"
  id("io.spring.dependency-management") version "1.1.7"
  jacoco
  id("org.sonarqube") version "7.6.0.18749"
  id("org.openapi.generator") version "7.28.0"
  id("com.gorylenko.gradle-git-properties") version "4.0.2"
  id("com.github.jk1.dependency-license-report") version "3.1.6"
}

group = "it.gov.pagopa.payhub"
version = "0.0.1"
description = "template-payments-java-repository"

java {
  toolchain {
    languageVersion = JavaLanguageVersion.of(21)
  }
}

tasks.withType<JavaCompile>().configureEach {
  options.encoding = "UTF-8"
  options.compilerArgs.addAll(listOf("-Xlint:unchecked", "-Xmaxwarns", "-1", "-Xlint:deprecation"))
}

configurations {
  compileOnly {
    extendsFrom(configurations.annotationProcessor.get())
  }
  compileClasspath {
    resolutionStrategy.activateDependencyLocking()
  }
  runtimeClasspath {
    resolutionStrategy.activateDependencyLocking()
  }
}

licenseReport {
  renderers =
    arrayOf(XmlReportRenderer("third-party-libs.xml", "Back-End Libraries"))
  outputDir = "$projectDir/dependency-licenses"
  filters = arrayOf(SpdxLicenseBundleNormalizer())
}
tasks.dependencies {
  finalizedBy(tasks.generateLicenseReport)
}

repositories {
  mavenCentral()
}

val springDocOpenApiVersion = "3.3.0"
val openApiToolsVersion = "0.2.13"
val micrometerOtelBridgeVersion = "1.8.0"
val micrometerPrometheusVersion = "1.18.0"
val httpClientVersion = "5.6.6"
val httpCoreVersion = "5.5.1"
val kafkaAppender = "0.2.0-RC2"
val kafkaClientVersion = "4.4.0"

// CVE Security dependencies
val jackson2DatabindVersion = "2.22.3"
val snappyJavaVersion = "1.1.10.9"
val lz4JavaVersion = "1.11.4"

dependencies {
  implementation("org.springframework.boot:spring-boot-starter-webmvc")
  implementation("org.springframework.boot:spring-boot-starter-opentelemetry")
  implementation("org.springframework.boot:spring-boot-starter-restclient")
  implementation("org.springframework.data:spring-data-commons")
  implementation("org.springframework.boot:spring-boot-starter-validation")
  implementation("org.springframework.boot:spring-boot-starter-security")
  implementation("org.springframework.boot:spring-boot-starter-actuator")
  implementation("org.springdoc:springdoc-openapi-starter-webmvc-ui:$springDocOpenApiVersion")
  implementation("io.micrometer:micrometer-tracing-bridge-otel:$micrometerOtelBridgeVersion")
  implementation("io.micrometer:micrometer-registry-prometheus:$micrometerPrometheusVersion")
  implementation("org.openapitools:jackson-databind-nullable:$openApiToolsVersion")
  implementation("org.apache.httpcomponents.client5:httpclient5:$httpClientVersion")
  implementation("org.apache.httpcomponents.core5:httpcore5-h2:$httpCoreVersion")
  implementation("org.apache.httpcomponents.core5:httpcore5:$httpCoreVersion")
  implementation("com.github.danielwegener:logback-kafka-appender:$kafkaAppender") {
    exclude(group = "org.apache.kafka", module = "kafka-clients")
  }
  implementation("org.apache.kafka:kafka-clients:$kafkaClientVersion") {
    exclude(group = "org.xerial.snappy", module = "snappy-java")
      exclude(group = "at.yawk.lz4", module = "lz4-java")
  }

  // CVE Security dependencies
  implementation("com.fasterxml.jackson.core:jackson-databind:$jackson2DatabindVersion")
  implementation("org.xerial.snappy:snappy-java:$snappyJavaVersion")
  implementation("at.yawk.lz4:lz4-java:$lz4JavaVersion")

  compileOnly("org.projectlombok:lombok")
  annotationProcessor("org.projectlombok:lombok")
  testAnnotationProcessor("org.projectlombok:lombok")

  //	Testing
  testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
  testImplementation("org.springframework.boot:spring-boot-starter-security-test")
  testImplementation("org.mockito:mockito-core")
  testImplementation("org.projectlombok:lombok")
}

tasks.withType<Test> {
  useJUnitPlatform()
  finalizedBy(tasks.jacocoTestReport)
}

val mockitoAgent = configurations.create("mockitoAgent")
dependencies {
  mockitoAgent("org.mockito:mockito-core") { isTransitive = false }
}
tasks {
  jar {
    from("${rootProject.projectDir}") {
      include("LICENSE.md")
      into("META-INF")
    }
  }
  test {
    jvmArgs("-javaagent:${mockitoAgent.asPath}")
    testLogging.events = setOf(TestLogEvent.FAILED)
    testLogging.exceptionFormat = TestExceptionFormat.FULL
  }
}

tasks.jacocoTestReport {
  dependsOn(tasks.test)
  reports {
    xml.required = true
  }
}

val projectInfo = mapOf(
  "artifactId" to project.name,
  "version" to project.version
)

configure<SourceSetContainer> {
  named("main") {
    java.srcDir("$projectDir/build/generated/src/main/java")
  }
}

springBoot {
  buildInfo()
  mainClass.value("it.gov.pagopa.template.TemplateApplication")
}

tasks.named<com.github.benmanes.gradle.versions.updates.DependencyUpdatesTask>("dependencyUpdates") {
  revision = "release"
  outputFormatter = "json"
  checkForGradleUpdate = false
  checkEmbeddedKotlin = false
  rejectPreReleases = true
}

tasks {
  val processResources by getting(ProcessResources::class) {
    filesMatching("**/application.yml") {
      expand(projectInfo)
    }
  }
  processResources.dependsOn("dependenciesBuild")
}

tasks.compileJava {
  dependsOn("dependenciesBuild")
}

tasks.register("dependenciesBuild") {
  group = "AutomaticallyGeneratedCode"
  description = "grouping all together automatically generate code tasks"

  dependsOn(
    "openApiGenerate"
  )
}

openApiGenerate {
  generatorName.set("spring")
  inputSpec.set("$rootDir/openapi/template-payments-java-repository.openapi.yaml")
  outputDir.set("$projectDir/build/generated")
  apiPackage.set("it.gov.pagopa.template.controller.generated")
  modelPackage.set("it.gov.pagopa.template.dto.generated")
  configOptions.set(
    mapOf(
      "generateJsonIncludeAnnotations" to "true",
      "generateJsonSetterNullsAnnotations" to "false",
      "dateLibrary" to "java8",
      "requestMappingMode" to "api_interface",
      "useSpringBoot4" to "true",
      "useJspecify" to "true",
      "useJackson3" to "true",
      "interfaceOnly" to "true",
      "useTags" to "true",
      "useBeanValidation" to "true",
      "generateConstructorWithAllArgs" to "true",
      "generatedConstructorWithRequiredArgs" to "true",
      "enumPropertyNaming" to "original",
      "additionalModelTypeAnnotations" to "@lombok.SuperBuilder(toBuilder = true)"
    )
  )
}
