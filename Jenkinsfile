// Minimal CI for the walking skeleton.
// Every push: test and build a Docker image for each backend app.
// Assumes the Jenkins agent has JDK 21, Maven and Docker installed.
// Later: only build the folders that changed, push images, deploy to Kubernetes.

pipeline {
    agent any

    options {
        timestamps()
        disableConcurrentBuilds()
    }

    environment {
        TAG = "${env.BUILD_NUMBER}"
    }

    stages {
        stage('Backend apps') {
            parallel {
                stage('api-gateway') {
                    steps { dir('api-gateway') { buildApp('api-gateway') } }
                }
                stage('auth-service') {
                    steps { dir('auth-service') { buildApp('auth-service') } }
                }
                stage('marketplace-service') {
                    steps { dir('marketplace-service') { buildApp('marketplace-service') } }
                }
                stage('chat-service') {
                    steps { dir('chat-service') { buildApp('chat-service') } }
                }
            }
        }
    }

    post {
        always {
            junit allowEmptyResults: true, testResults: '**/target/surefire-reports/*.xml'
        }
    }
}

// Test with Maven, then build the image (the Dockerfile compiles again inside the image).
def buildApp(String name) {
    sh 'mvn -B verify'
    sh "docker build -t oncampus-deals/${name}:${TAG} ."
}
