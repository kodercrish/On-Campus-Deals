// OnCampus Deals CI/CD. Runs on every push to main (GitHub webhook):
// test every service, retrain the ML models (recorded in MLflow, promoted only if better), build the six
// images, push them to Docker Hub tagged with the commit, then Ansible deploys that tag to Kubernetes
// (Vault, logging, MLflow and the app with Helm) and smoke-tests it. Last, a drift check on the live predictions.
// The tools (JDK, Maven, Node, Python, Docker CLI, kubectl, Helm, Ansible) are in the Jenkins image: devops/jenkins.

def javaServices = ['api-gateway', 'auth-service', 'marketplace-service', 'chat-service']
def allServices = javaServices + ['ml-service', 'web-frontend']

pipeline {
    agent any

    options {
        timestamps()
        disableConcurrentBuilds()
        buildDiscarder(logRotator(numToKeepStr: '20'))
        timeout(time: 60, unit: 'MINUTES')
    }

    environment {
        REGISTRY = 'docker.io/mysticmoose'
        // The tests that start containers (Testcontainers) reach them through the host.
        TESTCONTAINERS_HOST_OVERRIDE = 'host.docker.internal'
    }

    stages {
        stage('Prepare') {
            steps {
                script {
                    env.TAG = sh(returnStdout: true, script: 'git rev-parse --short=8 HEAD').trim()
                    currentBuild.description = "image tag ${env.TAG}"
                }
            }
        }

        stage('Test') {
            steps {
                script {
                    def tests = [:]
                    javaServices.each { svc ->
                        tests[svc] = { dir(svc) { sh 'mvn -B -q verify' } }
                    }
                    tests['web-frontend'] = {
                        dir('web-frontend') { sh 'npm ci --no-audit --no-fund && npm run lint && npm test && npm run build' }
                    }
                    tests['ml-service'] = {
                        dir('ml-service') {
                            sh 'python3 -m venv .venv && .venv/bin/pip install -q -r requirements-dev.txt && .venv/bin/python -m pytest -q'
                        }
                    }
                    parallel tests
                }
            }
        }

        stage('Train models') {
            environment {
                // The models in use, kept between builds: a new one only replaces them if it scores better.
                MODELS_HOME = "${env.JENKINS_HOME}/ml-models"
            }
            steps {
                dir('devops/ansible') { sh 'ansible-playbook mlops.yml' }
                dir('ml-service') {
                    sh '''
                        NODE=$(kubectl get nodes -o jsonpath='{.items[0].status.addresses[0].address}')
                        export MLFLOW_TRACKING_URI=http://$NODE:30500
                        mkdir -p "$MODELS_HOME"
                        rm -f release/*.joblib release/*.json
                        cp "$MODELS_HOME"/* release/ 2>/dev/null || true
                        # A new seed per build stands in for new data; the summary says what was promoted.
                        .venv/bin/python -m training.train_all --models-dir release --seed "$BUILD_NUMBER"
                        cp release/*.joblib release/*.json "$MODELS_HOME"/
                    '''
                }
            }
        }

        stage('Build images') {
            steps {
                script {
                    def builds = [:]
                    allServices.each { svc ->
                        builds[svc] = {
                            sh "docker build -q --build-arg APP_VERSION=${env.TAG} -t ${env.REGISTRY}/oncampus-${svc}:${env.TAG} ${svc}"
                        }
                    }
                    parallel builds
                }
            }
        }

        stage('Push images') {
            steps {
                withCredentials([usernamePassword(credentialsId: 'dockerhub', usernameVariable: 'HUB_USER', passwordVariable: 'HUB_TOKEN')]) {
                    sh 'echo "$HUB_TOKEN" | docker login -u "$HUB_USER" --password-stdin'
                }
                script {
                    allServices.each { svc ->
                        def image = "${env.REGISTRY}/oncampus-${svc}"
                        sh "docker push -q ${image}:${env.TAG}"
                        sh "docker tag ${image}:${env.TAG} ${image}:latest && docker push -q ${image}:latest"
                    }
                }
            }
        }

        stage('Deploy') {
            steps {
                dir('devops/ansible') {
                    // site.yml is idempotent: it makes sure Vault and logging are there, then rolls out this tag.
                    sh "ansible-playbook site.yml -e image_tag=${env.TAG}"
                }
            }
        }

        stage('Drift check') {
            steps {
                dir('ml-service') {
                    // Live predictions (from Elasticsearch) against the models' answers on the training data.
                    // A report to look at, not a gate: the HTML reports are kept with the build.
                    sh '''
                        .venv/bin/pip install -q -r requirements-drift.txt
                        kubectl -n logging port-forward svc/elasticsearch 19200:9200 > /dev/null 2>&1 &
                        PF=$!
                        sleep 3
                        .venv/bin/python -m monitoring.drift --models-dir release --es http://localhost:19200 --out drift                             || echo "drift check could not run"
                        kill $PF
                    '''
                    archiveArtifacts artifacts: 'drift/*', allowEmptyArchive: true
                }
            }
        }
    }

    post {
        always {
            junit allowEmptyResults: true, testResults: '**/target/surefire-reports/*.xml'
            sh 'docker logout || true'
        }
        success {
            echo "Deployed ${env.TAG}: http://oncampus.127.0.0.1.nip.io (with minikube tunnel running)"
        }
    }
}
