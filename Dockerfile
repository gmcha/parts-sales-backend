# ──────────────────────────────────────────────────────────────
# Spring Boot 4 / Java 25 멀티스테이지 표준 Dockerfile
#
# 사용법:
#   1) 이 파일을 자기 백엔드 레포 루트에 `Dockerfile` 이름으로 복사
#   2) 필요 시 EXPOSE 포트만 자기 서비스 포트로 수정
#   3) `docker build -t {service}-backend .`
#
# 멀티스테이지 이유:
#   - builder 단계 = JDK 포함 (빌드용, 무겁다)
#   - runtime 단계 = JRE만 (실행용, 가볍다)
#   - 최종 이미지에 소스/Gradle 캐시가 안 들어가서 보안·용량 모두 이득
# ──────────────────────────────────────────────────────────────

# ──── Build stage ────
FROM eclipse-temurin:25-jdk AS builder
WORKDIR /workspace

# 의존성 캐시 레이어 분리 — 소스만 바뀌면 dependency 다운로드 재사용
COPY gradlew ./
COPY gradle ./gradle
COPY build.gradle settings.gradle ./
RUN chmod +x gradlew && ./gradlew dependencies --no-daemon

COPY src ./src
RUN ./gradlew bootJar --no-daemon -x test

# ──── Runtime stage ────
FROM eclipse-temurin:25-jre
WORKDIR /app

# 비루트 사용자로 실행 (보안 모범 사례)
RUN groupadd -r spring && useradd -r -g spring spring
USER spring

COPY --from=builder /workspace/build/libs/*.jar app.jar

EXPOSE 8085
ENV SPRING_PROFILES_ACTIVE=docker

# graceful shutdown — Spring 의 server.shutdown=graceful 와 짝
STOPSIGNAL SIGTERM

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
