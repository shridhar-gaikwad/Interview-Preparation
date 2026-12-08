package com.preperation.devOps.cloud;

/*
=====================================================================================
                                  Kubernetes (K8s)
=====================================================================================
Kubernetes is an open-source container orchestration platform used to automate the deployment, scaling, management, and networking of containerized applications.
It provides a framework for running distributed systems resiliently, handling scaling and failover for your application, and providing deployment patterns.

    Container: A package containing an application and its dependencies.
    Orchestration: Automatically managing multiple containers.
    Deployment: Running your application in an environment.
    Scaling: Increasing or decreasing application instances.
    Management: Monitoring and maintaining application health.

Real-world example
    Suppose you developed an application using Java Spring Boot.
    You package it into a Docker image.

    Spring Boot Application
            |
            v
         Docker
            |
            v
       Docker Image
            |
            v
       Docker Container

       Now imagine your application has 100 containers running across 10 servers. Managing these containers manually becomes difficult.
       This is where Kubernetes comes into the picture. Kubernetes manages those containers across multiple machines automatically.

-------------------------------------------------------------------------------------
                                  Kubernetes Architecture
-------------------------------------------------------------------------------------
Kubernetes has a master-slave architecture. The master node is responsible for managing the cluster, while the worker nodes run the application containers. The master node contains components like the API server, scheduler, and controller manager, while the worker nodes contain components like the kubelet and kube-proxy.
Kubernetes architecture consists of two major parts:
    A) Control Plane
    B) Worker Nodes

    A) Control Plane
       The Control Plane is the brain of Kubernetes.
       It manages and controls the entire cluster.
       It contains four major components : API Server, Scheduler, Controller Manager, and etcd.

       1. API Server
        Main entry point of Kubernetes.
        Receives requests from kubectl and other components.
        Validates API requests.
        Reads and writes cluster state in etcd.

       2. Scheduler
        Decides which Worker Node should run a Pod.
        Checks CPU and memory availability.
        Considers scheduling constraints and policies.

       3. Controller Manager
        Runs Kubernetes controllers.
        Monitors actual cluster state.
        Tries to achieve desired state.

       4. etcd
        Distributed key-value store.
        Stores Kubernetes API data.
        Maintains cluster configuration and state.

    Suppose you execute:
        kubectl get pods or kubectl apply -f deployment.yaml

        Your request goes to the API Server.
        The API Server validates the request and persists the desired configuration in etcd.
        The Deployment Controller notices that a Deployment needs to be created and creates a ReplicaSet.
        The ReplicaSet Controller creates the required Pods.
        The Scheduler selects suitable Worker Nodes for those Pods.
        The Kubelet on each selected node starts the containers through the container runtime.
        This is how the Control Plane coordinates the deployment process.
    ------------------------------------------------------------------------
    B) Worker Nodes
         Worker Nodes are the machines that run your application containers.
         Each Worker Node contains three major components : Kubelet, Kube-Proxy, and Container Runtime.

         1. Kubelet
          Agent running on each Worker Node.
          Communicates with the API Server.
          Ensures assigned Pods are running.
          Reports node and Pod status.

         2. Kube-Proxy
          Implements Service networking rules on nodes
          Helps route traffic to Service endpoints.
          Handles load balancing for services.

         3. Container Runtime
          Software responsible for running containers.
          Pulls container images.
          Starts and stops containers.
          Examples: Docker, containerd, CRI-O.

  Remember:
    Control Plane = Brain of Kubernetes.
    Worker Node = Where application workloads run.

Most Important Commands
    1. kubectl get nodes  # List cluster nodes
    2. kubectl get pods -A  # List Pods across namespaces
    3. kubectl get deployments  # List Deployments
    4. kubectl get svc  # List Services
    5. kubectl describe pod POD_NAME  # Inspect Pod
    6. kubectl logs POD_NAME  # Check application logs
    7. kubectl logs POD_NAME --previous  # Check previous container logs
    8. kubectl exec -it POD_NAME -- sh  # Enter container shell
    9. kubectl apply -f file.yaml  # Deploy resources
    10. kubectl delete -f file.yaml  # Delete resources
    11. kubectl scale deployment NAME --replicas=3  # Scale application
    12. kubectl rollout status deployment/NAME  # Check rollout
    13. kubectl rollout undo deployment/NAME  # Rollback deployment
    14. kubectl get events  # Check events
    15. kubectl top pods  # Check resource usage

1. Kubernetes Basic Commands :
    kubectl cluster-info - Display cluster information.
    kubectl get nodes - List all Worker Nodes in the cluster.
    kubectl get nodes -o wide - List nodes with additional details (IP, OS, etc.).
    kubectl describe node <node-name> - Show detailed information about a Worker Node.
    kubectl logs <pod-name> - View logs of a specific Pod.

2. Pod Commands :
    kubectl get pods - List all Pods in the cluster.
    kubectl describe pod <pod-name> - Show detailed information about a Pod.
    kubectl logs <pod-name> - View logs of a specific Pod.
    kubectl exec -it <pod-name> -- /bin/bash - Access a running container in a Pod.
    kubectl logs -f <pod-name> - Follow logs of a specific Pod in real-time.
    kubectl get pods --all-namespaces - List Pods across all namespaces.
    kubectl delete pod <pod-name> - Delete a specific Pod.
    kubectl get pods --watch - Continuously watch for changes in Pod status.

3. Deployment Commands :
    kubectl get deployments - List all Deployments in the cluster.
    kubectl describe deployment <deployment-name> - Show detailed information about a Deployment.
    kubectl create deployment <deployment-name> --image=<image-name> - Create a new Deployment with a specified image.
    kubectl delete deployment <deployment-name> - Delete a specific Deployment.
    kubectl scale deployment <deployment-name> --replicas=<number> - Scale a Deployment to a specific number of replicas.
    kubectl rollout status deployment <deployment-name> - Check the rollout status of a Deployment.
    kubectl rollout undo deployment <deployment-name> - Roll back to the previous version of a Deployment.
    kubectl apply -f <deployment.yaml> - Create or update resources defined in a YAML file.
    kubectl set image deployment <deployment-name> <container-name>=<new-image> - Update the image of a container in a Deployment.

4. ConfigMap & Secret Commands
    kubectl get configmaps - List all ConfigMaps in the cluster.
    kubectl describe configmap <configmap-name> - Show detailed information about a ConfigMap.
    kubectl create configmap <configmap-name> --from-literal=<key>=<value> - Create a new ConfigMap from literal values.
    kubectl create configmap <configmap-name> --from-file=<file-path> - Create a new ConfigMap from a file.
    kubectl delete configmap <configmap-name> - Delete a specific ConfigMap.

    kubectl get secrets - List all Secrets in the cluster.
    kubectl describe secret <secret-name> - Show detailed information about a Secret.
    kubectl create secret generic <secret-name> --from-literal=<key>=<value> - Create a new Secret from literal values.
    kubectl create secret generic <secret-name> --from-file=<file-path> - Create a new Secret from a file.
    kubectl delete secret <secret-name> - Delete a specific Secret.
 */
public class Kubernetes {
}

/*
Q) Why isn't Docker alone enough?
    Docker is great for running a single container on a single machine, but it doesn't provide the tools to manage multiple containers across multiple machines.
    We need Kubernetes because managing containers manually becomes complex when applications grow. Kubernetes automates deployment,
    scaling, self-healing, service discovery, load balancing, and application updates across multiple machines.

Q) Difference between Container Deployment and Container Orchestration – Kubernetes
    Container Deployment :
        Faster startup.
        Portable application packaging.
        Better resource efficiency.
    Kubernetes (Container Orchestration) :
        Automated container deployment, scaling, and management.
        Load balancing and service discovery.
        Self-healing capabilities (auto-restart, auto-replication).
        Rolling updates and rollbacks.
        Centralized configuration management.

Q)  What problems does Kubernetes solve?
    1. Container Scheduling: Kubernetes automatically schedules containers to run on the most suitable nodes based on resource requirements and availability.
    2. Load Balancing: It distributes network traffic across multiple containers to ensure high availability and performance.
    3. Self-Healing: Kubernetes can automatically restart failed containers, replaces them, and reschedules them when nodes die.
    4. Service Discovery: It provides a way for containers to discover and communicate with each other using DNS names or environment variables.
    5. Automated Rollouts and Rollbacks: Kubernetes allows you to roll out changes to your application gradually and roll back if something goes wrong.
    6. Resource Management: It manages resources efficiently, ensuring that containers get the resources they need while preventing resource contention.
    7. Secret and Configuration Management: Kubernetes provides a way to manage sensitive information and configuration data separately from the application code.

Q) Control Plane vs Worker Node
    Control Plane           Worker Node
    ------------------------------------------
    Manages cluster         Runs applications

    API Server              Kubelet

    Scheduler               Kube-proxy

    Controller Manager      Container Runtime

    etcd                    Pods

Q) Explain Complete application deployment flow
    End-to-end Kubernetes workflow :
        Developer writes application code (Java Spring Boot application.)
                                    |
        Build Docker image (Package the application and dependencies.)
                                    |
        Push image to container registry (For example, Docker Hub or Amazon ECR.)
                                    |
        Apply Kubernetes YAML (kubectl apply -f deployment.yaml)
                                    |
        API Server receives request (Validates the deployment request and persists the desired state.)
                                    |
        Controllers create Pods (Deployment Controller creates a ReplicaSet, which creates Pods.)
                                    |
        Scheduler selects Worker Node (Selects suitable nodes for the Pods.)
                                    |
        Kubelet starts containers (Uses container runtime to run application containers.)
                                    |
        Service exposes application (Provides stable network access to eligible Pods.)
                                    |
                            Application deployed

 */
