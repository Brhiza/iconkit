pluginManagement {
    val useChinaMirror = System.getenv("CI") == null
    repositories {
        if (useChinaMirror) {
            maven { url = uri("https://maven.aliyun.com/repository/google") }
            maven { url = uri("https://maven.aliyun.com/repository/public") }
            maven { url = uri("https://maven.aliyun.com/repository/gradle-plugin") }
        }
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    val useChinaMirror = System.getenv("CI") == null
    repositories {
        mavenLocal()
        if (useChinaMirror) {
            maven { url = uri("https://maven.aliyun.com/repository/google") }
            maven { url = uri("https://maven.aliyun.com/repository/public") }
        }
        google()
        mavenCentral()
        maven { url = uri("https://brhiza.github.io/orange-ui/maven") }
    }
}

rootProject.name = "toast-icon-pack"
