# syntax=docker/dockerfile:1

# ---------- 1단계: 빌드 (JDK + Gradle) ----------
FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace

# 빌드 설정이 그대로면 이 층(layer)은 캐시를 재사용한다 → 소스만 고쳤을 때 의존성을 다시 받지 않는다
COPY gradlew settings.gradle build.gradle ./
COPY gradle ./gradle
RUN chmod +x gradlew && ./gradlew --no-daemon dependencies > /dev/null

COPY src ./src
RUN ./gradlew --no-daemon bootJar -x test

# ---------- 2단계: 실행 (JRE만) ----------
# 빌드 도구·소스가 빠진 작은 이미지. 공격받을 수 있는 면적도 줄어든다.
FROM eclipse-temurin:21-jre
WORKDIR /app

# root가 아닌 전용 계정으로 실행한다
RUN groupadd --system app && useradd --system --gid app --no-create-home app
COPY --from=build /workspace/build/libs/*.jar /app/app.jar
USER app

ENV TZ=Asia/Seoul
EXPOSE 8080
# 컨테이너 메모리 한도의 75%까지 힙으로 쓴다 (고정 -Xmx 대신)
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "/app/app.jar"]
