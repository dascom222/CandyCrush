#!/bin/bash
# Fallback gradle wrapper script
if [ -f gradle/wrapper/gradle-wrapper.jar ]; then
    exec java -jar gradle/wrapper/gradle-wrapper.jar "$@"
else
    echo "Gradle wrapper not found, using system gradle"
    exec gradle "$@"
fi
