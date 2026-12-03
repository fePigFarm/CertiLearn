# ---------------------------------------------------------------------------
# certilearn-server 镜像构建模板
# 在仓库根目录执行：
#   docker build -f deploy/docker/backend.Dockerfile -t certilearn-server:latest .
# ---------------------------------------------------------------------------
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build

# 先复制 pom，利用依赖层缓存
COPY backend/pom.xml ./pom.xml
RUN mvn -B -q dependency:go-offline

COPY backend/src ./src
RUN mvn -B -q -DskipTests package

# ---------------------------------------------------------------------------
FROM eclipse-temurin:21-jre
WORKDIR /app

ENV TZ=Asia/Shanghai \
    JAVA_OPTS="-Xms256m -Xmx512m" \
    SPRING_PROFILES_ACTIVE=prod

RUN groupadd -r certilearn && useradd -r -g certilearn certilearn \
    && mkdir -p /data/certilearn/logs /data/certilearn/uploads \
    && chown -R certilearn:certilearn /data/certilearn /app

COPY --from=build /build/target/certilearn-server-*.jar /app/app.jar
RUN chown certilearn:certilearn /app/app.jar

USER certilearn

EXPOSE 8080

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar /app/app.jar"]
