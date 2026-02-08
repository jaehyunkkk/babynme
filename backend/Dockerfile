# 1단계: 빌드 스테이지
FROM eclipse-temurin:25-jdk AS build
WORKDIR /backend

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

# 2단계: 실행 스테이지
FROM eclipse-temurin:25-jre
WORKDIR /backend

# FFmpeg 및 이미지 메타데이터 처리를 위한 jhead 설치
# apt-get update 후 설치하고, 용량을 줄이기 위해 캐시 파일을 삭제합니다.
RUN apt-get update && apt-get install -y \
    ffmpeg \
    && rm -rf /var/lib/apt/lists/*

# 빌드된 jar 파일 복사
COPY --from=build /backend/build/libs/*.jar app.jar

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]