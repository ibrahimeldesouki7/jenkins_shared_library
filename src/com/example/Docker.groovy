#!/usr/bin/env groovy

package com.example
class Docker implements Serializable {
    def script
    Docker(script) {
        this.script = script
    }
// notify that this imageName variable is
    def buildDockerImage(String imageName) {
        script.echo 'building the Docker image ...'
        script.sh "docker build -t $imageName ."
    }

    def dockerLogin() {
        script.withCredentials([script.usernamePassword(credentialsId: 'Dockerhub-repo', passwordVariable: 'PASS', usernameVariable: 'USER')
        ]) {
            script.sh 'echo $PASS | docker login -u $USER --password-stdin'
        }
    }

    def dockerPush(String imageName) {
        script.sh "docker push $imageName"
    }

}