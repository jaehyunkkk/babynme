# 1단계: 빌드 스테이지
FROM eclipse-temurin:25-jdk AS build
WORKDIR /S14P11A602

# Gradle 래퍼 및 설정 파일 복사
COPY gradlew .
COPY gradle gradle
COPY build.gradle .
COPY settings.gradle .

# 실행 권한 부여 및 의존성 다운로드
RUN chmod +x gradlew
RUN ./gradlew dependencies --no-daemon

# 소스 복사 및 빌드
COPY src src
RUN ./gradlew clean bootJar --no-daemon

# 2단계: 실행 스테이지 (용량을 줄이기 위해 JRE 사용 권장, 없을 시 JDK 사용)
FROM eclipse-temurin:25-jre
WORKDIR /S14P11A602

# 빌드된 jar 파일 복사
COPY --from=build /S14P11A602/build/libs/*.jar app.jar

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]

