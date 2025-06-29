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

#!/usr/bin/env groovy

package com.example
class Docker implements Serializable {
    def script

    Docker(script) {
        this.script = script
    }



    def versionIncrement() {
        script.echo "incrementing the app version ..."
        script.sh '''mvn build-helper:parse-version versions:set \
            -DnewVersion=\\\${parsedVersion.majorVersion}.\\\${parsedVersion.minorVersion}.\\\${parsedVersion.nextIncrementalVersion} \
            versions:commit'''

        def matcher = script.readFile('pom.xml') =~ '<version>(.+)</version>'
        def version = matcher[0][1]
        script.env.IMAGE_NAME = "${IMAGE_REPO}:$version-$BUILD_NUMBER"
    }

    def buildImage(String imageName) {
        script.echo "building the docker image ..."
        script.sh  "docker buildx build --platform linux/amd64 -t ${IMAGE_NAME} --push ."
    }

    def dockerLogin() {
        script.withCredentials([script.usernamePassword(credentialsId: 'Dockerhub-repo', passwordVariable: 'PASS', usernameVariable: 'USER')]) {
            script.sh '''
                echo \$PASS | docker login -u \$USER --password-stdin && echo \$?
            '''
        }
    }

    def dockerPush(String imageName) {
        script.sh "docker push $imageName"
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
    def deployApp(String TAG) {
        echo 'Deploying Docker Compose file to EC2....'

        def ec2Instance = "ec2-user@13.60.20.176"
        def shellCmd = "bash ./server-cmds.sh ${IMAGE_NAME}"

            // Jenkins securely creates and transfers a temporary .env file with secrets to the remote server for deployment, then deletes it locally for security.
            // Load the password securely from Jenkins credentials
            withCredentials([string(credentialsId: 'POSTGRES_PASSWORD', variable: 'PG_PASS')]) {

                // Write a secure .env file dynamically
                writeFile file: '.env', text: """
                    IMAGE=${IMAGE_NAME}
                    POSTGRES_PASSWORD=${PG_PASS}
                    """

                sshagent(['ec2-server-key']) {
                    // Copy files to the EC2 instance
                    sh "scp -o StrictHostKeyChecking=no .env ${ec2Instance}:/home/ec2-user/"
                    sh "scp -o StrictHostKeyChecking=no server-cmds.sh ${ec2Instance}:/home/ec2-user/"
                    sh "scp -o StrictHostKeyChecking=no docker-compose.yaml ${ec2Instance}:/home/ec2-user/"

                    // Execute the script remotely
                    sh "ssh -o StrictHostKeyChecking=no ${ec2Instance} ${shellCmd}"
                }

                // Clean up local .env (optional)
                sh 'rm -f .env'
    }

    def commitversionUpdate() {
        script.withCredentials([script.usernamePassword(credentialsId: 'GitLab-credentials', passwordVariable: 'PASS', usernameVariable: 'USER')]) {
            script.sh '''
                git config --global user.email "jenkins@example.com"
			    git config --global user.name "jenkins"
			    git status
			    git branch
			    git config --list
			    git remote set-url origin https://\$USER:\$PASS@gitlab.com/group14822410/java-maven-app.git
                git add .
                git commit -m "ci: version bump"
                git push origin HEAD:${BRANCH_NAME}
            '''
        }
    }
}
