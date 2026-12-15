# certilearn-server 镜像构建
# 在仓库根目录执行：
#   docker build -f deploy/docker/backend.Dockerfile -t certilearn-server:latest .
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build

# 先复制 pom 下载依赖，利用层缓存（改代码时不重下依赖）
COPY backend/pom.xml ./pom.xml
RUN mvn -B -q dependency:go-offline

COPY backend/src ./src
RUN mvn -B -q -DskipTests package

# 运行阶段：只需要 JRE
FROM eclipse-temurin:21-jre
WORKDIR /app

# TZ 不设的话容器是 UTC，日志时间会比北京时间少 8 小时
# SPRING_PROFILES_ACTIVE=prod 会激活 application-prod.yml，
# 其中的 DB_URL / DB_USERNAME / DB_PASSWORD / REDIS_HOST 必须运行时注入
ENV TZ=Asia/Shanghai \
    JAVA_OPTS="-Xms256m -Xmx512m" \
    SPRING_PROFILES_ACTIVE=prod

# 非 root 运行；预建日志与上传目录，与 prod 配置里的路径对应
RUN groupadd -r certilearn && useradd -r -g certilearn certilearn \
    && mkdir -p /data/certilearn/logs /data/certilearn/uploads \
    && chown -R certilearn:certilearn /data/certilearn /app

COPY --from=build /build/target/certilearn-server-*.jar /app/app.jar
RUN chown certilearn:certilearn /app/app.jar

USER certilearn

EXPOSE 8080

# 用 sh -c 展开 $JAVA_OPTS；exec 让 java 直接成为 PID 1，
# 使 SIGTERM 能到达 JVM，server.shutdown: graceful 才会生效。
# 不加 exec 时 PID 1 是 sh，信号可能被吞掉，等 10 秒后容器被 SIGKILL。
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
