package com.jobmatch.app.core.util

object SkillNormalizer {

    private val synonyms: Map<String, String> = mapOf(
        "js" to "javascript",
        "ecmascript" to "javascript",
        "ts" to "typescript",
        "reactjs" to "react",
        "react.js" to "react",
        "react native" to "react native",
        "nodejs" to "node.js",
        "node" to "node.js",
        "nextjs" to "next.js",
        "next" to "next.js",
        "vuejs" to "vue.js",
        "vue" to "vue.js",
        "angularjs" to "angular",
        "k8s" to "kubernetes",
        "tf" to "terraform",
        "py" to "python",
        "python3" to "python",
        "golang" to "go",
        "c#" to "csharp",
        "c++" to "cpp",
        "postgres" to "postgresql",
        "pg" to "postgresql",
        "mongo" to "mongodb",
        "compose" to "jetpack compose",
        "android compose" to "jetpack compose",
        "jetpack compose" to "jetpack compose",
        "dagger" to "hilt",
        "dagger hilt" to "hilt",
        "dagger2" to "hilt",
        "coroutines" to "kotlin coroutines",
        "kotlin coroutines" to "kotlin coroutines",
        "rest" to "rest api",
        "restful" to "rest api",
        "rest apis" to "rest api",
        "rest api" to "rest api",
        "graphql" to "graphql",
        "ci/cd" to "ci/cd",
        "cicd" to "ci/cd",
        "github actions" to "ci/cd",
        "aws" to "aws",
        "amazon web services" to "aws",
        "gcp" to "gcp",
        "google cloud" to "gcp",
        "google cloud platform" to "gcp",
        "azure" to "azure",
        "ml" to "machine learning",
        "ai" to "artificial intelligence",
        "llm" to "llms",
        "llms" to "llms",
        "sql" to "sql",
        "sqlite" to "sqlite",
        "room" to "room",
        "unit test" to "unit testing",
        "unit tests" to "unit testing",
        "unit testing" to "unit testing",
        "junit" to "unit testing",
        "mvvm" to "mvvm",
        "clean architecture" to "clean architecture"
    )

    fun normalize(skill: String): String {
        val cleaned = skill
            .trim()
            .lowercase()
            .replace(Regex("\\s+"), " ")
            .trimEnd('.', ',', ';', ':')
        return synonyms[cleaned] ?: cleaned
    }

    fun areEquivalent(a: String, b: String): Boolean =
        normalize(a) == normalize(b)

    fun knownSkillDisplayNames(): List<String> = listOf(
        "Kotlin", "Java", "Android", "Jetpack Compose", "Kotlin Coroutines", "Flow",
        "Hilt", "Room", "Retrofit", "OkHttp", "WorkManager", "DataStore", "MVVM",
        "Clean Architecture", "Unit Testing", "Espresso", "Robolectric", "Git",
        "REST API", "GraphQL", "CI/CD", "Firebase", "SQL", "SQLite",
        "Python", "JavaScript", "TypeScript", "React", "React Native", "Next.js",
        "Node.js", "Go", "Rust", "C++", "C#", "Swift", "iOS", "Flutter", "Dart",
        "Docker", "Kubernetes", "Terraform", "AWS", "GCP", "Azure",
        "PostgreSQL", "MongoDB", "Redis", "Kafka", "Spring Boot", "Django", "FastAPI",
        "Machine Learning", "LLMs", "HTML", "CSS", "Tailwind CSS", "Linux"
    )
}
