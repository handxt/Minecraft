// Vendored Paperclip launcher (PaperMC/Paperclip v3.0.4, MIT) with Twice defaults:
//   - bundlerRepoDir defaults to .twice instead of the server root
//   - the downloaded vanilla jar lands directly in .twice instead of a cache/ subdir
// Everything else is unchanged from upstream. See license.txt.

dependencies {
    implementation("io.sigpipe:jbsdiff:1.0")
}

// Upstream sources are kept byte-identical except for the two defaults above,
// so the upstream checkstyle rules (applied to all subprojects) are skipped here.
tasks.withType<org.gradle.api.plugins.quality.Checkstyle>().configureEach {
    enabled = false
}

tasks.jar {
    manifest {
        attributes("Main-Class" to "io.papermc.paperclip.Main")
    }
    from(configurations.runtimeClasspath.get().map { file ->
        if (file.isDirectory) file else zipTree(file)
    })
    from(layout.projectDirectory.file("license.txt")) {
        into("META-INF/license")
        rename { "paperclip-LICENSE.txt" }
    }
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    exclude("META-INF/*.SF", "META-INF/*.DSA", "META-INF/*.RSA")
}
