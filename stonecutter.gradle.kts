plugins {
    id("dev.kikugie.stonecutter")
    id("net.neoforged.moddev") version "2.0.151" apply false
    id("dev.leialoha.publish") apply false
}

stonecutter active "26.3"

stonecutter parameters {
    replacements {
        string(current.parsed >= "26.1") {
            replace("ResourceLocation", "Identifier")
        }
    }
}

tasks.withType<Wrapper>().configureEach {
    gradleVersion = "9.8.2"
    distributionType = Wrapper.DistributionType.BIN
    distributionSha256Sum = "21bd5da2de49b642904077f38c0efdc7778e92b3ed0889392dca61b97e389607"
}
