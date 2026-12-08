#!/usr/bin/env bash
# Maven Wrapper script
set -e

MAVEN_WRAPPER_VERSION="3.2.0"
MAVEN_WRAPPER_JAR=".mvn/wrapper/maven-wrapper.jar"

if [ ! -f "$MAVEN_WRAPPER_JAR" ]; then
    echo "Baixando Maven Wrapper..."
    curl -s -o "$MAVEN_WRAPPER_JAR" "https://repo.maven.apache.org/maven2/org/apache/maven/wrapper/maven-wrapper/${MAVEN_WRAPPER_VERSION}/maven-wrapper-${MAVEN_WRAPPER_VERSION}.jar"
fi

java -jar "$MAVEN_WRAPPER_JAR" "$@"
