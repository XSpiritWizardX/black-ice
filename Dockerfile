FROM eclipse-temurin:21-jdk
WORKDIR /app
COPY Main.java Arena.java Web.java ./
RUN javac *.java
COPY web web
COPY images images
COPY corrupted_descent_audio corrupted_descent_audio
ENV PORT=10000
EXPOSE 10000
CMD ["java","-Djava.awt.headless=true","Web"]
