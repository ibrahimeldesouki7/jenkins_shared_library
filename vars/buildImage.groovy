#!/usr/bin/env groovy

def call() {
    echo 'building the Docker image ...'
    withCredentials([usernamePassword(credentialsId: 'Dockerhub-repo', passwordVariable: 'PASS', usernameVariable: 'USER')
    ]) {
        sh 'docker build -t itotti10/demo-app:jma-2.2 .'
        sh "echo $PASS | docker login -u $USER --password-stdin"
        sh 'docker push itotti10/demo-app:jma-2.2'
    }
}