plugins {
    id("java-library")
    id("maven-publish")
}

group = "io.ltr8"
version = "0.1.0-SNAPSHOT"

repositories {
    mavenCentral()
}

java {
    // Part of the publication, not an extra: a consumer reading this API in an IDE is the audience.
    withSourcesJar()
    withJavadocJar()
}

dependencies {
    testImplementation(platform("org.junit:junit-bom:6.0.3"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
    // Java 21 is the baseline whichever JDK runs the build: javac refuses a language feature or an API newer than it.
    options.release.set(21)
    // -module: javac lints a module name with a component ending in a digit, and `ltr8` is the name.
    options.compilerArgs.addAll(listOf("-Xlint:all", "-Xlint:-module"))
}

tasks.withType<Javadoc> {
    options.encoding = "UTF-8"
    // Every doclint group except `missing`: an obvious accessor is clearer undocumented than wrapped in a restatement
    // of its name. Gradle has no doclint setting, so the flag rides in the key and `-quiet` is a filler value.
    (options as StandardJavadocDocletOptions).addStringOption("Xdoclint:all,-missing", "-quiet")
}

tasks.withType<Test> {
    useJUnitPlatform()
}

// No remote repository: `publishToMavenLocal` is what a consuming build needs until a release is decided.
publishing {
    publications {
        create<MavenPublication>("mavenJava") {
            from(components["java"])
            pom {
                name.set(project.name)
                description.set(
                    "An implementation of I-Regexp (RFC 9485): parse a pattern and match whole strings in linear time"
                )
                licenses {
                    license {
                        name.set("The Apache License, Version 2.0")
                        url.set("https://www.apache.org/licenses/LICENSE-2.0.txt")
                    }
                }
            }
        }
    }
}
