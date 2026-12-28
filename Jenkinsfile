// StayLynf Dual-Sided PG & Co-Living Platform — Declarative Jenkins CI/CD Pipeline
// Runs inside a reproducible Dockerized Android + Node.js build agent (ci/Dockerfile.android).

pipeline {
    agent {
        dockerfile {
            filename 'ci/Dockerfile.android'
            args '-v $HOME/.gradle:/root/.gradle'
        }
    }

    options {
        timestamps()
        ansiColor('xterm')
        buildDiscarder(logRotator(numToKeepStr: '15', artifactNumToKeepStr: '5'))
        timeout(time: 30, unit: 'MINUTES')
        disableConcurrentBuilds()
    }

    environment {
        GRADLE_OPTS = '-Dorg.gradle.daemon=false -Dorg.gradle.jvmargs="-Xmx4096m"'
        CI = 'true'
    }

    stages {
        stage('Checkout & Jira Gate') {
            steps {
                script {
                    def branchOrMsg = env.CHANGE_BRANCH ?: env.BRANCH_NAME ?: sh(
                        script: 'git log -1 --pretty=%s',
                        returnStdout: true
                    ).trim()

                    echo "Validating Jira ticket key (PG-N) on: ${branchOrMsg}"
                    if (branchOrMsg != 'main' && !(branchOrMsg ==~ /.*PG-\d+.*/)) {
                        error("Build blocked: branch or commit must reference a Jira ticket key (e.g. PG-28). Found: ${branchOrMsg}")
                    }
                }
            }
        }

        stage('Backend Quality Gate (Cloudflare Worker)') {
            steps {
                dir('backend') {
                    sh 'npm ci'
                    sh 'npx tsc --noEmit'
                    sh 'npm test'
                }
            }
        }

        stage('Android Unit Tests') {
            steps {
                sh './gradlew --no-daemon :core:model:test :app-owner:testDebugUnitTest :app-tenant:testDebugUnitTest'
            }
            post {
                always {
                    junit allowEmptyResults: true, testResults: '**/build/test-results/**/*.xml'
                }
            }
        }

        stage('Build R8 Release APKs') {
            parallel {
                stage('StayLynf Manager (:app-owner)') {
                    steps {
                        sh './gradlew --no-daemon :app-owner:assembleRelease'
                    }
                }
                stage('StayLynf Resident (:app-tenant)') {
                    steps {
                        sh './gradlew --no-daemon :app-tenant:assembleRelease'
                    }
                }
            }
        }

        stage('Build Signed Play Store AABs (main only)') {
            when {
                branch 'main'
            }
            steps {
                withCredentials([
                    file(credentialsId: 'staylynf-release-keystore', variable: 'STAYLYNF_KEYSTORE_PATH'),
                    string(credentialsId: 'staylynf-keystore-password', variable: 'STAYLYNF_KEYSTORE_PASSWORD'),
                    string(credentialsId: 'staylynf-key-alias', variable: 'STAYLYNF_KEY_ALIAS'),
                    string(credentialsId: 'staylynf-key-password', variable: 'STAYLYNF_KEY_PASSWORD')
                ]) {
                    sh './gradlew --no-daemon :app-owner:bundleRelease :app-tenant:bundleRelease'
                }
            }
        }
    }

    post {
        success {
            archiveArtifacts(
                artifacts: 'app-owner/build/outputs/apk/release/*.apk, app-tenant/build/outputs/apk/release/*.apk, app-owner/build/outputs/bundle/release/*.aab, app-tenant/build/outputs/bundle/release/*.aab, app-owner/build/outputs/mapping/release/mapping.txt, app-tenant/build/outputs/mapping/release/mapping.txt',
                allowEmptyArchive: true,
                fingerprint: true
            )
            echo 'StayLynf CI/CD Pipeline PASSED: Backend tests, Android unit tests, and R8 release artifacts verified.'
        }
        failure {
            echo 'StayLynf CI/CD Pipeline FAILED: Inspect stage logs and JUnit test reports.'
        }
        always {
            cleanWs(deleteDirs: true, notFailBuild: true)
        }
    }
}
