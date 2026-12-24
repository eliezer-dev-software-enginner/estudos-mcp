plugins {
    `java-library`
    `maven-publish`
    application
}

// No JitPack, GROUP e VERSION vêm do repositório e da tag do Git.
val jitpackBuild = System.getenv("JITPACK") == "true"
group = if (jitpackBuild) System.getenv("GROUP") else "dev.eliezer"
version = if (jitpackBuild) System.getenv("VERSION") else "1.0.0"

repositories {
    mavenCentral()
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(17))
    }
    withSourcesJar()
    withJavadocJar()
}

application {
    mainClass.set("dev.eliezer.Main2")
}

dependencies {
    implementation(platform("io.modelcontextprotocol.sdk:mcp-bom:2.1.0"))
    implementation("io.modelcontextprotocol.sdk:mcp")

    testImplementation(platform("org.junit:junit-bom:6.0.0"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.jar {
    manifest {
        attributes(
            "Automatic-Module-Name" to "dev.eliezer.mcp",
            "Implementation-Title" to "eliezer-dev-mcp",
            "Implementation-Version" to project.version.toString()
        )
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.compilerArgs.add("-Xlint:all")
}

tasks.javadoc {
    options.encoding = "UTF-8"
}

tasks.test {
    useJUnitPlatform()
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            artifactId = "eliezer-dev-mcp"
            from(components["java"])
            pom {
                name.set("eliezer-dev-mcp")
                description.set("Meus testes com MCP.")
                licenses {
                    license {
                        name.set("MIT License")
                        url.set("https://opensource.org/licenses/MIT")
                    }
                }
            }
        }
    }
}
