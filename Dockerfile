# Images of the database and the two server processes: --target db, auth and world.

FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY . .
# A Windows checkout has CRLF files; without this the "Build:" line always says +dirty.
RUN if [ -d .git ]; then git config core.autocrlf true && git config core.filemode false; fi
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -q -pl tbc-auth,tbc-world,tbc-content -am package -DskipTests \
 && mkdir /out \
 && cp tbc-auth/target/tbc-auth-0.1.0-SNAPSHOT.jar /out/tbc-auth.jar \
 && cp tbc-world/target/tbc-world-0.1.0-SNAPSHOT.jar /out/tbc-world.jar \
 && java -jar tbc-content/target/tbc-content-0.1.0-SNAPSHOT.jar sql --content content --out /out/server-changes.sql

# MySQL that fills the four TBC databases on the first start with an empty volume.
FROM mysql:8.4 AS db
COPY docker/db/install.sh /docker-entrypoint-initdb.d/10-tbc.sh
COPY docker/db/prepare.sh /usr/local/bin/prepare
RUN sed -i 's/\r$//' /docker-entrypoint-initdb.d/10-tbc.sh /usr/local/bin/prepare \
 && chmod 755 /docker-entrypoint-initdb.d/10-tbc.sh /usr/local/bin/prepare
COPY --from=build /out/server-changes.sql /
# install.sh writes the marker last, so a half-filled database never counts as healthy.
HEALTHCHECK --interval=5s --timeout=5s --start-period=60m \
    CMD test -f /var/lib/mysql/tbc-installed && mysqladmin ping -h 127.0.0.1 --silent

# Detour path finding (native/tbc-nav). The server runs without it, but then ignores mmaps.
FROM maven:3.9-eclipse-temurin-21 AS native
RUN apt-get update && apt-get install -y --no-install-recommends cmake g++ make \
 && rm -rf /var/lib/apt/lists/*
WORKDIR /src
COPY native native
RUN cmake -S native/tbc-nav -B /tmp/nav -DCMAKE_BUILD_TYPE=Release \
 && cmake --build /tmp/nav -j \
 && mkdir /out && cp native/tbc-nav/tbcnav.so /out/libtbcnav.so

FROM eclipse-temurin:21-jre AS runtime
WORKDIR /app
RUN useradd --uid 10001 --no-create-home tbc
COPY docker/healthcheck.sh /usr/local/bin/healthcheck
RUN sed -i 's/\r$//' /usr/local/bin/healthcheck && chmod 755 /usr/local/bin/healthcheck

FROM runtime AS auth
COPY --from=build /out/tbc-auth.jar ./
COPY conf/realmd.conf.dist conf/realmd.conf
USER tbc
EXPOSE 3724
HEALTHCHECK --interval=5s --timeout=3s --start-period=1m CMD ["healthcheck", "auth"]
ENTRYPOINT ["java", "-jar", "tbc-auth.jar", "conf/realmd.conf"]

FROM runtime AS world
COPY --from=native /out/libtbcnav.so native/
COPY --from=build /out/tbc-world.jar ./
COPY conf/mangosd.conf.dist conf/mangosd.conf
COPY content content
USER tbc
EXPOSE 8085
HEALTHCHECK --interval=5s --timeout=3s --start-period=10m CMD ["healthcheck", "world"]
ENTRYPOINT ["java", "-Djava.library.path=native", "-jar", "tbc-world.jar", "conf/mangosd.conf"]
