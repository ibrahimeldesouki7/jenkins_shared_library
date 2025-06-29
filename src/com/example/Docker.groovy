/*
#!/usr/bin/env groovy

package com.example
class Docker implements Serializable {
    def script
    Docker(script) {
        this.script = script
    }

    def buildDockerImage(String imageName) {
        script.echo 'building the Docker image ...'
        script.sh "docker build -t $imageName ."
    }

    def dockerLogin() {
        script.withCredentials([script.usernamePassword(credentialsId: 'Dockerhub-repo', passwordVariable: 'PASS', usernameVariable: 'USER')
        ]) {
            script.sh 'echo "$PASS" | docker login -u "$USER" --password-stdin'
        }
    }

    def dockerPush(String imageName) {
        script.sh "docker push $imageName"
    }
}
*/

package com.example

class Docker implements Serializable {
    def script

    Docker(script) {
        this.script = script
    }

    def versionIncrement() {
        script.echo "Incrementing the app version ..."
        script.sh '''mvn build-helper:parse-version versions:set \
            -DnewVersion=\\${parsedVersion.majorVersion}.\\${parsedVersion.minorVersion}.\\${parsedVersion.nextIncrementalVersion} \
            versions:commit'''

        def matcher = script.readFile('pom.xml') =~ '<version>(.+)</version>'
        def version = matcher[0][1]
        script.env.IMAGE_NAME = "${script.env.IMAGE_REPO}:${version}-${script.env.BUILD_NUMBER}"
    }

    def buildImage(String imageName) {
        script.echo "Building Docker image ${imageName} ..."
        script.sh "docker buildx build --platform linux/amd64 -t ${imageName} --push ."
    }

    def dockerLogin() {
        script.withCredentials([script.usernamePassword(credentialsId: 'Dockerhub-repo', passwordVariable: 'PASS', usernameVariable: 'USER')]) {
            script.sh '''
                echo $PASS | docker login -u $USER --password-stdin
            '''
        }
    }

    def dockerPush(String imageName) {
        script.sh "docker push ${imageName}"
    }

    def deployApp(String imageName) {
        script.echo 'Deploying Docker Compose file to EC2...'

        def ec2Instance = "ec2-user@13.60.20.176"
        def shellCmd = "bash ./server-cmds.sh ${imageName}"

        script.withCredentials([script.string(credentialsId: 'POSTGRES_PASSWORD', variable: 'PG_PASS')]) {
            script.writeFile file: '.env', text: """
                IMAGE=${imageName}
                POSTGRES_PASSWORD=${script.env.PG_PASS}
            """

            script.sshagent(['ec2-server-key']) {
                script.sh "scp -o StrictHostKeyChecking=no .env ${ec2Instance}:/home/ec2-user/"
                script.sh "scp -o StrictHostKeyChecking=no server-cmds.sh ${ec2Instance}:/home/ec2-user/"
                script.sh "scp -o StrictHostKeyChecking=no docker-compose.yaml ${ec2Instance}:/home/ec2-user/"
                script.sh "ssh -o StrictHostKeyChecking=no ${ec2Instance} ${shellCmd}"
            }

            script.sh 'rm -f .env'
        }
    }

    def commitVersionUpdate() {
        script.withCredentials([script.usernamePassword(credentialsId: 'GitLab-credentials', passwordVariable: 'PASS', usernameVariable: 'USER')]) {
            script.sh """
                git config --global user.email "jenkins@example.com"
                git config --global user.name "jenkins"
                git remote set-url origin https://${script.env.USER}:${script.env.PASS}@gitlab.com/group14822410/java-maven-app.git
                git fetch origin
                git checkout -B ${script.env.BRANCH_NAME} origin/${script.env.BRANCH_NAME}
                git add .
                git commit -m "ci: version bump" || echo "No changes to commit"
                git push origin HEAD:${script.env.BRANCH_NAME}
            """
        }
    }
}





/*
    def deployApp(String TAG) {
        script.echo "deploying the Docker images $TAG to EC2 ..."
        def shellCmd = "bash ./server-cmds.sh $TAG"
        def ec2Instance = "ec2-user@13.60.20.176"

        script.sshagent(['ec2-server-key']) {
        // or we can use this fuction 
        // script.withCredentials([sshUserPrivateKey(credentialsId: 'ec2-server-key')]) { (but script.sshagent is more secure)
            script.sh '''
                scp -o StrictHostKeyChecking=no server-cmds.sh ${ec2Instance}:/home/ec2-user
                scp -o StrictHostKeyChecking=no docker-compose.yaml ${ec2Instance}:/home/ec2-user
                ssh -o StrictHostKeyChecking=no ${ec2Instance} ${shellCmd}
            '''
        }
        // scp -v (verbose) for execution details and for debugging
    }
*/
