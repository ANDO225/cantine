FROM eclipse-temurin:21-jdk AS build
WORKDIR /src
COPY src ./src
RUN mkdir bin && javac -encoding UTF-8 -d bin $(find src -name "*.java") \
 && cp src/cantine/style.css bin/cantine/

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /src/bin ./bin
ENV HOST=0.0.0.0 DATA_DIR=/app/data
RUN mkdir -p /app/data
EXPOSE 8080
CMD ["java","-cp","bin","cantine.MainWeb"]
