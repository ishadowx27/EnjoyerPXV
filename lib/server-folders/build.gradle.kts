import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
}

group = "top.kagg886.pmf.server"
version = "1.0"

// Plain Java-and-Kotlin code, so it can be tested on a computer against real servers (see the "Server folders" workflow).
kotlin {
    jvmToolchain(25)

    jvm {
        compilerOptions {
            jvmTarget = JvmTarget.JVM_17
        }
    }

    sourceSets {
        jvmMain.dependencies {
            api(libs.okio)
            // SMB: Windows shares, NAS boxes, ZimaOS; dcerpc lists a server's shares.
            implementation(libs.smbj)
            implementation(libs.dcerpc)
            // SFTP: folders over SSH.
            implementation(libs.jsch)
            implementation(libs.bouncycastle)
            // FTP.
            implementation(libs.commons.net)
        }

        jvmTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}
