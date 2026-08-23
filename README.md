# 🚀 Jenkins Shared Library for `java-maven-app`

[![Jenkins](https://img.shields.io/badge/Jenkins-Shared_Library-335061?style=flat-square&logo=jenkins&logoColor=white)](https://www.jenkins.io/doc/book/pipeline/shared-libraries/)
[![Groovy](https://img.shields.io/badge/Groovy-5.0-4298B8?style=flat-square&logo=apache-groovy&logoColor=white)](https://groovy-lang.org/)
[![Target App](https://img.shields.io/badge/Target_Project-05.java--maven--app-6DB33F?style=flat-square&logo=spring-boot&logoColor=white)](https://gitlab.com/group14822410/java-maven-app)
[![Target Branch](https://img.shields.io/badge/Branch-jenkins__shared__lib-5B6987?style=flat-square&logo=git&logoColor=white)](https://gitlab.com/group14822410/java-maven-app)
[![Docker](https://img.shields.io/badge/Docker-Buildx_%26_Push-2496ED?style=flat-square&logo=docker&logoColor=white)](https://www.docker.com/)
[![AWS](https://img.shields.io/badge/AWS-EC2_Deployment-232F3E?style=flat-square&logo=amazon-aws&logoColor=white)](https://aws.amazon.com/)
[![GitLab](https://img.shields.io/badge/GitLab-CI%2FCD-FC6D26?style=flat-square&logo=gitlab&logoColor=white)](https://gitlab.com/)

A specialized **Jenkins Pipeline Shared Library** written in **Groovy** to automate and standardize the CI/CD pipeline for the **`05.java-maven-app`** project (specifically on its **`jenkins_shared_lib`** / **`jenkins-shared-lib`** branch).

---

## 📌 Table of Contents

- [Overview & Relationship](#-overview--relationship)
- [Architecture & Integration Flow](#-architecture--integration-flow)
- [Technologies & Tools Used](#-technologies--tools-used)
- [Repository Structure](#-repository-structure)
- [Global Variables (`vars/`) Catalog](#-global-variables-vars-catalog)
- [Core Helper Class (`src/com/example/Docker.groovy`)](#-core-helper-class-srcomexampledockergroovy)
- [Usage in `05.java-maven-app` (`Jenkinsfile`)](#-usage-in-05java-maven-app-jenkinsfile)
- [Required Jenkins Credentials](#-required-jenkins-credentials)
- [Security & Deployment Architecture](#-security--deployment-architecture)
- [License](#-license)

---

## 📖 Overview & Relationship

This shared library is designed to decouple pipeline logic from the **`05.java-maven-app`** application repository:

```
 ┌─────────────────────────────────────────────────────────────┐
 │                05.java-maven-app                            │
 │                (Branch: jenkins_shared_lib)                 │
 └──────────────────────────────┬──────────────────────────────┘
                                │ Dynamically imports via:
                                │ modernSCM(GitSCMSource)
                                ▼
 ┌─────────────────────────────────────────────────────────────┐
 │                09.jenkins_shared_library                    │
 │  - vars/ (buildJar, buildImage, dockerLogin, deployApp...)  │
 │  - src/com/example/Docker.groovy                            │
 └──────────────────────────────┬──────────────────────────────┘
                                │ Executes against:
                                ▼
 ┌───────────────────┬───────────────────┬─────────────────────┐
 │   Apache Maven    │   Docker Buildx   │   AWS EC2 Deploy    │
 │   Package & Bump  │   Image & Hub     │   SSH / Compose     │
 └───────────────────┴───────────────────┴─────────────────────┘
```

- **Target Application**: [`05.java-maven-app`](https://gitlab.com/group14822410/java-maven-app.git) (Spring Boot Web App)
- **Target Branch**: `jenkins_shared_lib` / `jenkins-shared-lib`
- **Dynamic Retrieval**: Loaded at pipeline runtime using Jenkins `library identifier` syntax with `GitLab-credentials`.

---

## 🔄 Architecture & Integration Flow

### Pipeline Interaction Exhibit

```text
+---------------------------------------------------------------------------------------------------------+
|                                    SHARED LIBRARY INTEGRATION FLOW                                      |
+---------------------------------------------------------------------------------------------------------+
|                                                                                                         |
|   +-------------------------------------------------------------+                                       |
|   |         05.java-maven-app / Jenkinsfile                     |                                       |
|   |         library identifier: 'jenkins_shared_library@main'   |                                       |
|   +------------------------------+------------------------------+                                       |
|                                  |                                                                      |
|                                  v                                                                      |
|   +-------------------------------------------------------------------------------------------------+   |
|   |                      09.jenkins_shared_library (Pipeline Steps)                                 |   |
|   |                                                                                                 |   |
|   |   1. versionIncrement()  --> Increments pom.xml & computes dynamic IMAGE_NAME tag               |   |
|   |   2. buildJar()          --> Runs 'mvn package' on active branch                                |   |
|   |   3. buildImage(TAG)     --> Runs 'docker buildx build --platform linux/amd64 -t TAG --push'    |   |
|   |   4. dockerLogin()       --> Injects Dockerhub-repo credentials for docker login                 |   |
|   |   5. dockerPush(TAG)     --> Pushes image to Docker Hub repository                              |   |
|   |   6. deployApp(TAG)      --> Injects POSTGRES_PASSWORD, SCPs docker-compose.yaml & runs EC2     |   |
|   |   7. versionUpdate()     --> Commits version bump to java-maven-app remote repository            |   |
|   +-------------------------------------------------------------------------------------------------+   |
|                                                  |                                                      |
|                 +--------------------------------+-------------------------------+                      |
|                 |                                |                               |                      |
|                 v                                v                               v                      |
|   +---------------------------+    +---------------------------+   +----------------------------+       |
|   |       Apache Maven        |    |    Docker Hub Registry    |   |       Target Host          |       |
|   |  - versions-maven-plugin  |    |  - itotti10/demo-app:TAG  |   |  - AWS EC2 (13.60.20.176)  |       |
|   |  - build-helper-plugin    |    |  - Linux/AMD64 Buildx     |   |  - Docker Compose Stack    |       |
|   +---------------------------+    +---------------------------+   +----------------------------+       |
|                                                                                                         |
+---------------------------------------------------------------------------------------------------------+
```

```mermaid
flowchart TD
    APP[05.java-maven-app\nBranch: jenkins_shared_lib] -->|library identifier| LIB[09.jenkins_shared_library]

    subgraph PipelineSteps ["Library Steps (vars/)"]
        LIB --> STEP1[versionIncrement]
        LIB --> STEP2[buildJar]
        LIB --> STEP3[buildImage & dockerLogin]
        LIB --> STEP4[deployApp]
        LIB --> STEP5[versionUpdate]
    end

    subgraph ClassCore ["src/com/example/Docker.groovy"]
        STEP1 --> DOCKER_CLASS[Docker.groovy\nCPS Serializable]
        STEP3 --> DOCKER_CLASS
        STEP4 --> DOCKER_CLASS
        STEP5 --> DOCKER_CLASS
    end

    subgraph Targets ["Target Infrastructure"]
        DOCKER_CLASS -->|Bumps Version| POM[pom.xml]
        DOCKER_CLASS -->|Pushes Image| HUB[(Docker Hub: itotti10/demo-app)]
        DOCKER_CLASS -->|SSH Agent & Compose| EC2[AWS EC2: 13.60.20.176]
        DOCKER_CLASS -->|Git Commit & Push| GIT[(GitLab: java-maven-app)]
    end
```

---

## 🛠️ Technologies & Tools Used

| Category | Technology / Tool | Version | Purpose |
|:---|:---|:---|:---|
| **Scripting Language** | **Apache Groovy** | `5.0` | Object-oriented pipeline steps and helper classes |
| **Pipeline Engine** | **Jenkins Pipeline** | Shared Libraries | Dynamic SCM library retrieval and execution |
| **Target Application** | **Spring Boot / Java** | `2.3.4` / `8` | Target web application being built and deployed |
| **Build & Versioning** | **Apache Maven** | `3.9+` | Compilation, packaging, and version automation (`versions-maven-plugin`) |
| **Container Engine** | **Docker & Buildx** | `linux/amd64` | Cross-platform image build and container registry delivery |
| **Container Registry**| **Docker Hub** | Cloud Registry | Image host (`itotti10/demo-app`) |
| **Container Orchestration**| **Docker Compose** | `3.8` | Multi-container setup (Spring Boot App + PostgreSQL) |
| **Target Cloud Host** | **AWS EC2** | Amazon Linux | Production deployment host (`ec2-user@13.60.20.176`) |
| **Secrets & SSH Auth** | **Jenkins Plugins** | `withCredentials`, `sshagent` | Safe credential injection and non-interactive SSH deployment |
| **SCM & Version Control** | **GitLab** | HTTPS API | Repository hosting and automated version commits |

---

## 📂 Repository Structure

```plaintext
09.jenkins_shared_library/
├── .gitignore                          # Ignores IDE files (.idea/) and runtime JARs (lib/)
├── lib/                                # Groovy 5.0 runtime JARs for IDE syntax & AST support
│   ├── groovy-5.0.0-alpha-1.jar
│   └── ...
├── src/                                # Reusable Groovy source classes
│   └── com/
│       └── example/
│           └── Docker.groovy           # Core orchestration logic (Serializable class)
└── vars/                               # Global step definitions (callable in Jenkinsfile)
    ├── buildJar.groovy                 # Executes 'mvn package'
    ├── buildImage.groovy               # Builds & pushes Docker image via Docker.groovy
    ├── dockerLogin.groovy              # Authenticates with Docker Hub via Docker.groovy
    ├── dockerPush.groovy               # Pushes tagged image via Docker.groovy
    ├── versionIncrement.groovy         # Bumps pom.xml patch version via Docker.groovy
    ├── versionUpdate.groovy            # Commits version changes to GitLab via Docker.groovy
    └── deployApp.groovy                # Deploys application to AWS EC2 via Docker.groovy
```

---

## 📋 Global Variables (`vars/`) Catalog

| Step | Signature | Description |
|:---|:---|:---|
| **`buildJar()`** | `buildJar()` | Logs the current branch name and runs `mvn package`. |
| **`versionIncrement()`** | `versionIncrement()` | Uses `build-helper` & `versions:set` to increment patch version in `pom.xml` and exports `IMAGE_NAME`. |
| **`buildImage(imageName)`** | `buildImage(String imageName)` | Runs `docker buildx build --platform linux/amd64 -t ${imageName} --push .`. |
| **`dockerLogin()`** | `dockerLogin()` | Injects `Dockerhub-repo` credentials and authenticates with Docker Hub. |
| **`dockerPush(imageName)`** | `dockerPush(String imageName)` | Pushes the tagged container image to Docker Hub. |
| **`deployApp(TAG)`** | `deployApp(String TAG)` | Injects `POSTGRES_PASSWORD`, generates `.env`, copies `docker-compose.yaml` to EC2 via `sshagent(['ec2-server-key'])`, starts containers, and cleans up `.env`. |
| **`versionUpdate()`** | `versionUpdate()` | Injects `GitLab-credentials`, creates a `ci: version bump` commit, and pushes to `java-maven-app.git`. |

---

## 🧩 Core Helper Class (`src/com/example/Docker.groovy`)

The class `com.example.Docker` implements `Serializable` (ensuring CPS pipeline resume capability):

- **`versionIncrement()`**:
  ```groovy
  script.sh '''mvn build-helper:parse-version versions:set \
      -DnewVersion=\\${parsedVersion.majorVersion}.\\${parsedVersion.minorVersion}.\\${parsedVersion.nextIncrementalVersion} \
      versions:commit'''
  ```
- **`deployApp(String imageName)`**:
  - Dynamically builds a temporary `.env` with injected `${PG_PASS}` and `${imageName}`.
  - Uses `script.sshagent(['ec2-server-key'])` to SCP `.env`, `server-cmds.sh`, and `docker-compose.yaml` to `ec2-user@13.60.20.176`.
  - Executes `bash ./server-cmds.sh ${imageName}` on the EC2 host.
  - Removes local `.env` immediately (`rm -f .env`).
- **`commitVersionUpdate()`**:
  - Sets Git user identity to `jenkins@example.com`.
  - Pushes commits securely using `${USER}:${PASS}` back to `gitlab.com/group14822410/java-maven-app.git`.

---

## 💡 Usage in `05.java-maven-app` (`Jenkinsfile`)

Here is how **`05.java-maven-app`** (`jenkins_shared_lib` branch) invokes this library:

```groovy
#!/usr/bin/env groovy

// 1. Dynamically retrieve this shared library from GitLab
library identifier: 'jenkins_shared_library@main', retriever: modernSCM(
    [$class: 'GitSCMSource',
     remote: 'https://gitlab.com/group14822410/jenkins_shared_library.git',
     credentialsId: 'GitLab-credentials']
)

def gv

pipeline {
    agent any
    tools {
        maven 'maven-3.9'
    }
    stages {
        stage("init") {
            steps {
                script {
                    gv = load "script.groovy"
                }
            }
        }
        stage("build jar") {
            steps {
                script {
                    buildJar()
                }
            }
        }
        stage("build and push image") {
            steps {
                script {
                    buildImage 'itotti10/demo-app:jma-2.6'
                    dockerLogin()
                    dockerPush 'itotti10/demo-app:jma-2.6'
                }
            }
        }
        stage("deploy") {
            steps {
                script {
                    gv.deployApp()
                }
            }
        }
    }
}
```

---

## ⚙️ Required Jenkins Credentials

Configure these credentials inside Jenkins (**Manage Jenkins → Credentials**):

| Credential ID | Kind | Used By | Description |
|:---|:---|:---|:---|
| **`GitLab-credentials`** | Username with Password | `modernSCM`, `commitVersionUpdate()` | Authenticates SCM checkout and Git version commits |
| **`Dockerhub-repo`** | Username with Password | `dockerLogin()` | Authenticates with Docker Hub registry |
| **`POSTGRES_PASSWORD`** | Secret text | `deployApp()` | Injected into `.env` for database container startup |
| **`ec2-server-key`** | SSH Username with Private Key | `deployApp()` | SSH private key for passwordless EC2 deployment |

---

## 🔒 Security & Deployment Architecture

1. **In-Memory Secret Handling**: Database passwords (`POSTGRES_PASSWORD`) are never committed to version control; they are injected into `.env` only during deployment and deleted immediately after.
2. **SSH Agent Authentication**: Private keys are managed via the Jenkins `sshagent` plugin, avoiding exposed private key files on build agent disks.
3. **Multi-Platform Support**: Built using `docker buildx` targeting `linux/amd64` to ensure binary compatibility on cloud EC2 instances.

---

## 📄 License

This project is licensed under the MIT License.
