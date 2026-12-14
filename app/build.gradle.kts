plugins {
    application
    // Packages a fat jar (all dependencies inside) via the shadowJar task.
    alias(libs.plugins.shadow)
}

repositories {
    mavenCentral()
}

dependencies {
    // CSG operations; only JcsgMeshBuilder may use it.
    implementation(libs.jcsg)

    // JCSG's PropertyStorage (created with every CSG) loads javafx.scene.paint.Color.
    // Color is plain Java and needs no native library, so one platform's jars run on
    // any OS. Still never call CSG.toJavaFXMesh(): that needs the real JavaFX runtime.
    implementation(variantOf(libs.javafx.base) { classifier("win") })
    implementation(variantOf(libs.javafx.graphics) { classifier("win") })
}

// Compile for Java 21 to match the classroom JDK, whatever JDK runs Gradle.
java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

application {
    // Entry point of the fat jar.
    mainClass = "quick.blockout.App"
    // Name of the start scripts made by installDist: bin/quick-blockout(.bat).
    applicationName = "quick-blockout"
}

// The fat jar: build/libs/quick-blockout.jar (instead of the default app-all.jar).
tasks.shadowJar {
    archiveFileName = "quick-blockout.jar"
}

// "gradlew run" builds the demo models; "gradlew run --args=..." runs any command.
tasks.named<JavaExec>("run") {
    args("demo")
}
