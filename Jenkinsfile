
pipeline {
    agent any

    tools {
        maven "MAVEN3.9"
        jdk "JAVA17"
    }

    options {
        disableConcurrentBuilds()
        skipDefaultCheckout(true)
    }

    triggers {
        githubPush()
    }

    environment {
        registryCredential = 'ecr:us-east-1:awscred'
        appRegistry = '400714277794.dkr.ecr.us-east-1.amazonaws.com/deploypulse'
        ecrRegistry = 'https://400714277794.dkr.ecr.us-east-1.amazonaws.com'
        cluster = 'deploypulse-cluster'
        service = 'deploypulse-service'
        AWS_DEFAULT_REGION = 'us-east-1'
    }

    stages {

        stage('Fetch Code') {
            steps {
                checkout scm
            }
        }

        stage('Build') {
            steps {
                sh 'mvn clean package -DskipTests'
            }

            post {
                success {
                    echo 'Archiving WAR artifact...'
                    archiveArtifacts artifacts: 'target/*.war',
                                     fingerprint: true
                }
            }
        }

        stage('Unit Test') {
            steps {
                sh 'mvn test'
                sh 'mvn jacoco:report'
            }

            post {
                always {
                    junit 'target/surefire-reports/TEST-*.xml'
                }
            }
        }

        stage('Checkstyle Analysis') {
            steps {
                sh 'mvn checkstyle:checkstyle'
                sh 'mvn checkstyle:check'
            }
        }

        stage('Sonar Code Analysis') {
            environment {
                scannerHome = tool 'SONARSCANNER'
            }

            steps {
                withSonarQubeEnv('sonar-server') {
                    sh '''
                        APP_VERSION=$(mvn help:evaluate -Dexpression=project.version -q -DforceStdout)

                        ${scannerHome}/bin/sonar-scanner \
                        -Dsonar.projectKey=deploypulse \
                        -Dsonar.projectName=DeployPulse \
                        -Dsonar.projectVersion="$APP_VERSION" \
                        -Dsonar.sources=src/main/java \
                        -Dsonar.tests=src/test/java \
                        -Dsonar.java.binaries=target/classes \
                        -Dsonar.java.test.binaries=target/test-classes \
                        -Dsonar.junit.reportPaths=target/surefire-reports \
                        -Dsonar.coverage.jacoco.xmlReportPaths=target/site/jacoco/jacoco.xml \
                        -Dsonar.sourceEncoding=UTF-8
                    '''
                }
            }
        }

        stage('Quality Gate') {
            steps {
                timeout(time: 10, unit: 'MINUTES') {
                    script {
                        def qualityGate = waitForQualityGate()

                        if (qualityGate.status != 'OK') {
                            error "Quality Gate failed: ${qualityGate.status}"
                        }

                        echo 'Quality Gate passed successfully!'
                    }
                }
            }
        }

        stage('Build App Image') {
            steps {
                sh 'docker build -t ${appRegistry}:${BUILD_NUMBER} .'
            }
        }

        stage('Upload App Image') {
            steps {
                script {
                    docker.withRegistry(ecrRegistry, registryCredential) {
                        docker.image("${appRegistry}:${BUILD_NUMBER}").push()
                        docker.image("${appRegistry}:${BUILD_NUMBER}").push('latest')
                    }
                }
            }
        }

        stage('Deploy to ECS') {
            steps {
                withCredentials([[
                    $class: 'AmazonWebServicesCredentialsBinding',
                    credentialsId: 'awscred'
                ]]) {
                    sh '''
                        echo "Deploying DeployPulse to Amazon ECS..."

                        aws ecs update-service \
                            --cluster "$cluster" \
                            --service "$service" \
                            --force-new-deployment \
                            --region "$AWS_DEFAULT_REGION" \
                            --no-cli-pager

                        echo "Waiting for ECS service stability..."

                        aws ecs wait services-stable \
                            --cluster "$cluster" \
                            --services "$service" \
                            --region "$AWS_DEFAULT_REGION"

                        echo "ECS service is stable."
                    '''
                }
            }
        }
    }

    post {
        success {
            echo 'CI/CD Pipeline completed successfully!'
        }

        failure {
            echo 'CI/CD Pipeline failed!'
        }
    }
}
