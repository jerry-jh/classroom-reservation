# 1단계: 소스를 jar로 만든다. JDK와 Gradle 캐시는 최종 이미지에 남지 않는다.
FROM eclipse-temurin:17-jdk AS build
WORKDIR /workspace
# 의존성을 먼저 받아 두면, 소스만 바뀌었을 때 이 층을 다시 쓴다.
COPY gradlew settings.gradle build.gradle ./
COPY gradle gradle
RUN ./gradlew dependencies --configuration runtimeClasspath --no-daemon -q > /dev/null
COPY src src
RUN ./gradlew bootJar --no-daemon -q && mv build/libs/*.jar app.jar

# 2단계: 실행에 필요한 JRE와 jar만 담는다.
FROM eclipse-temurin:17-jre
WORKDIR /app
RUN useradd --system --uid 10001 --no-create-home app
COPY --from=build /workspace/app.jar app.jar
USER app
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
