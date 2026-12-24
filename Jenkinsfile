pipeline {
    agent any
    tools {
        jdk 'Java 21'
        maven 'Maven 3'
    }
    stages {
        stage('Validate and Test') {
            steps {
                sh 'mvn -B clean verify'
            }
            post {
                always {
                    junit 'target/surefire-reports/TEST-*.xml'
                    archiveArtifacts artifacts: 'target/site/jacoco/**', allowEmptyArchive: true
                }
            }
        }
        stage('Build Container') {
            when { branch 'main' }
            steps {
                sh 'docker build -t "$IMAGE_NAME:$GIT_COMMIT" .'
            }
        }
        stage('Publish Container') {
            when { branch 'main' }
            steps {
                withCredentials([usernamePassword(credentialsId: 'container-registry',
                        usernameVariable: 'REGISTRY_USER', passwordVariable: 'REGISTRY_PASSWORD')]) {
                    sh '''
                        echo "$REGISTRY_PASSWORD" | docker login "$REGISTRY_URL" \
                          --username "$REGISTRY_USER" --password-stdin
                        docker tag "$IMAGE_NAME:$GIT_COMMIT" "$REGISTRY_URL/$IMAGE_NAME:$GIT_COMMIT"
                        docker push "$REGISTRY_URL/$IMAGE_NAME:$GIT_COMMIT"
                    '''
                }
            }
        }
    }
}
