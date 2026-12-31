plugins {
    `java-gradle-plugin`
}

sourceSets.main {
    java {
        srcDir("../lapi/src/main/java")
        include("dev/leialoha/publish/**")
    }
}

tasks.compileJava {
    options.encoding = "UTF-8"
    options.release = 17
}

gradlePlugin.plugins.register("leialohaPublish") {
    id = "dev.leialoha.publish"
    implementationClass = "dev.leialoha.publish.LeialohaPublishPlugin"
}
