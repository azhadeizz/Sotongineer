FROM eclipse-temurin:21-jdk
WORKDIR /app
COPY ["FOP HACKATHON", "./"]
RUN rm -rf out && mkdir out && find . -name "*.java" > files.txt && javac -encoding UTF-8 -d out @files.txt
EXPOSE 8080
CMD ["sh", "-c", "[ -f /etc/secrets/config.txt ] && cp /etc/secrets/config.txt . ; exec java -cp out Server"]
