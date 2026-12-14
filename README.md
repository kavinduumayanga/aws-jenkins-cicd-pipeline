# End-to-End CI/CD Pipeline on AWS with Jenkins

**DeployPulse** — automated software delivery from GitHub to Amazon ECS.

![Jenkins](https://img.shields.io/badge/Jenkins-CI%2FCD-D24939?style=flat-square&logo=jenkins&logoColor=white)
![AWS](https://img.shields.io/badge/AWS-Cloud-232F3E?style=flat-square&logo=amazonwebservices&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-2496ED?style=flat-square&logo=docker&logoColor=white)
![SonarQube](https://img.shields.io/badge/SonarQube-4E9BCD?style=flat-square&logo=sonarqube&logoColor=white)
![GitHub](https://img.shields.io/badge/GitHub-Webhooks-181717?style=flat-square&logo=github&logoColor=white)

![Java 17](https://img.shields.io/badge/Java-17-ED8B00?style=flat-square&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-4.2.0-6DB33F?style=flat-square&logo=springboot&logoColor=white)
![Maven](https://img.shields.io/badge/Maven-3.9.9-C71A36?style=flat-square&logo=apachemaven&logoColor=white)
![Tomcat](https://img.shields.io/badge/Apache_Tomcat-11-F8DC75?style=flat-square&logo=apachetomcat&logoColor=black)
![License](https://img.shields.io/badge/License-MIT-blue?style=flat-square)

[Architecture](#architecture) · [CI/CD pipeline](#cicd-pipeline) · [Results](#project-results) · [Technical report (PDF)](docs/technical-report.pdf)

## Project overview

I built this project to gain hands-on experience with Jenkins and AWS by automating the full software delivery process. Instead of manually building and deploying an application, I used Jenkins to handle testing, code quality, containerization and cloud deployment in a single pipeline.

DeployPulse is a small Spring Boot and Thymeleaf dashboard that displays the application version, uptime and health. It is intentionally simple so the focus remains on CI/CD and cloud infrastructure.

## Architecture

![DeployPulse architecture showing GitHub webhook, nine Jenkins stages, SonarQube quality gate, ECR image transfer and ECS deployment](docs/architecture.png)

A merge into `main` sends a GitHub webhook to Jenkins. After the Quality Gate passes, Jenkins builds and pushes a Docker image to Amazon ECR, then requests a new ECS deployment using the AWS CLI. ECS pulls the image from ECR and runs it on Fargate. An Application Load Balancer routes requests to healthy tasks, and CloudWatch collects container logs.

## CI/CD pipeline

| # | Stage | What it does |
|:--:|---|---|
| 01 | Fetch Code | Checks out the source code from GitHub. |
| 02 | Build | Builds and archives the WAR artifact using Maven. |
| 03 | Unit Test | Runs automated tests and generates JaCoCo coverage. |
| 04 | Checkstyle Analysis | Checks and enforces Java coding standards. |
| 05 | Sonar Code Analysis | Sends code analysis and coverage to SonarQube. |
| 06 | Quality Gate | Stops the pipeline if the gate does not pass. |
| 07 | Build App Image | Packages the WAR in an Apache Tomcat Docker image. |
| 08 | Upload App Image | Pushes build-number and `latest` image tags to ECR. |
| 09 | Deploy to ECS | Starts a new deployment and waits for service stability. |

The pipeline is maintained as code in the [Jenkinsfile](Jenkinsfile). Jenkins builds the `main` branch using **Pipeline script from SCM**, with GitHub push events as the trigger.

## Infrastructure and tools

| Component | Configuration |
|---|---|
| Jenkins | Ubuntu EC2 (`t2.medium`), Java 21 runtime, Java 17 builds |
| SonarQube | Docker on a separate Ubuntu EC2 (`t3.medium`) |
| Build and quality | Maven, JUnit, Mockito, Checkstyle, JaCoCo, SonarScanner |
| Container | Apache Tomcat 11, Java 17, WAR deployed as `ROOT.war` |
| AWS region | `us-east-1` |
| Image registry | Amazon ECR — `deploypulse` |
| Deployment | ECS Fargate — `deploypulse-cluster` / `deploypulse-service` |
| Networking | Application Load Balancer, IP target group, security groups |
| Health and logs | `/actuator/health`, CloudWatch Logs |

AWS credentials and the SonarQube token are managed through Jenkins Credentials, not committed to source control.

## Project results

| Result | Outcome |
|---|---|
| End-to-end Jenkins pipeline | All 9 stages completed successfully |
| SonarQube Quality Gate | Passed |
| Initial local automated tests | 28 passed |
| Initial local Checkstyle violations | 0 |
| Initial local line coverage | 96.23% |
| Automatic deployment | DeployPulse v1.0.0 → v1.1.0 |

The final version upgrade was verified through the ALB after merging a change into `main`. The test and coverage numbers above are from the initial local application validation, not the final CI/CD run. The report includes a successful manual pipeline run and separate evidence of the webhook delivery and version upgrade.

## Challenges and solutions

| Challenge | How I resolved it |
|---|---|
| Jenkins plugin signature verification failed | Switched to a newer weekly release without disabling signature verification. |
| SonarQube blocked the private webhook address | Allowed the Jenkins private IP while keeping webhook validation enabled. |
| Jenkins could not find the ECR credential | Installed the missing Amazon ECR plugin. |
| ECS task was outside an ALB-enabled zone | Aligned ECS subnets with the ALB Availability Zones. |
| ECS health checks timed out | Increased task resources and adjusted the grace period and timeout. |
| GitHub webhook delivery and triggering issues | Checked Jenkins SCM and trigger settings, then retried the delivery. |

## Run locally

**Prerequisites:** Java 17; Docker is optional. The project includes the Maven Wrapper.

```bash
git clone https://github.com/kavinduumayanga/aws-jenkins-cicd-pipeline.git
cd aws-jenkins-cicd-pipeline
./mvnw clean verify
java -jar target/deploypulse-1.1.0.war
```

Open [localhost:8080](http://localhost:8080). The health endpoint is `/actuator/health`.

To run the packaged WAR inside Docker instead:

```bash
docker build -t deploypulse:local .
docker run --rm -p 127.0.0.1:8081:8080 -e APP_PLATFORM=docker deploypulse:local
```

Open [localhost:8081](http://localhost:8081).

## Technical documentation

[**Read the complete technical project report (PDF)**](docs/technical-report.pdf)

The report includes the architecture, EC2 setup, Jenkins and SonarQube configurations, AWS infrastructure, successful pipeline, deployment screenshots and the problems I encountered along the way.

## What I learned

This project strengthened my understanding of Pipeline as Code, automated quality checks, Docker image delivery, AWS container services and troubleshooting real deployment issues.

> This is a hands-on learning project, not a production-hardened environment. A production setup should use least-privilege IAM roles, HTTPS, immutable image references, non-root containers and a supported SonarQube database. Unused AWS resources and demo credentials should be removed to avoid unnecessary costs and security risks.

## Author

**Kavindu Umayanga** · [GitHub](https://github.com/kavinduumayanga)

## License

MIT — see [LICENSE](LICENSE).
