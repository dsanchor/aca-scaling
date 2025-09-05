# ACA Scaling Load Test API

Spring Boot 3.4 REST API for testing autoscaling scenarios in Azure Container Apps (ACA) or Kubernetes environments.

## Features

- **Memory Load Testing**: Incremental memory allocation to test memory-based autoscaling
- **CPU Load Testing**: Configurable CPU stress testing with multiple threads and intensity levels
- **Combined Testing**: Simultaneous memory and CPU stress testing
- **Gradual Allocation**: Progressive memory allocation for testing scaling thresholds
- **Real-time Monitoring**: System status and resource usage tracking
- **Prometheus Metrics**: Built-in metrics for monitoring and alerting

## API Endpoints

### Memory Testing
- `POST /api/v1/load-test/memory?sizeKb={amount}` - Allocate memory
- `POST /api/v1/load-test/memory/gradual?targetMb={target}&incrementMb={increment}&intervalSeconds={interval}` - Gradual allocation
- `POST /api/v1/load-test/memory/gradual/stop` - Stop gradual allocation
- `DELETE /api/v1/load-test/memory?allocationId={id}` - Clear specific allocation
- `DELETE /api/v1/load-test/memory` - Clear all allocations

### CPU Testing
- `POST /api/v1/load-test/cpu?durationSeconds={time}&threads={count}&intensity={level}` - Start CPU stress
- `POST /api/v1/load-test/cpu/stop` - Stop CPU stress

### Combined Testing
- `POST /api/v1/load-test/combined?memoryKb={memory}&cpuDurationSeconds={time}&cpuThreads={threads}&cpuIntensity={intensity}` - Combined test

### Monitoring
- `GET /api/v1/load-test/status` - Get system status
- `GET /actuator/health` - Health check
- `GET /actuator/metrics` - Application metrics
- `GET /actuator/prometheus` - Prometheus metrics

## Usage Examples

### Memory Testing
```bash
# Allocate 100MB of memory
curl -X POST "http://localhost:8080/api/v1/load-test/memory?sizeKb=102400"

# Gradual memory allocation: 500MB target, 50MB increments every 10 seconds
curl -X POST "http://localhost:8080/api/v1/load-test/memory/gradual?targetMb=500&incrementMb=50&intervalSeconds=10"

# Clear all memory allocations
curl -X DELETE "http://localhost:8080/api/v1/load-test/memory"
```

### CPU Testing
```bash
# CPU stress for 60 seconds with 4 threads, intensity 8
curl -X POST "http://localhost:8080/api/v1/load-test/cpu?durationSeconds=60&threads=4&intensity=8"

# Stop CPU stress test
curl -X POST "http://localhost:8080/api/v1/load-test/cpu/stop"
```

### Combined Testing
```bash
# Combined test: 200MB memory + 120s CPU stress
curl -X POST "http://localhost:8080/api/v1/load-test/combined?memoryKb=204800&cpuDurationSeconds=120&cpuThreads=4&cpuIntensity=7"
```

### Monitoring
```bash
# Check system status
curl -X GET "http://localhost:8080/api/v1/load-test/status"

# Health check
curl -X GET "http://localhost:8080/actuator/health"
```

## Building and Running

### Local Development
```bash
# Build the application
mvn clean package

# Run locally
mvn spring-boot:run

# Or run the JAR
java -jar target/aca-scaling-loadtest-0.0.1-SNAPSHOT.jar
```

### Docker
```bash
# Build Docker image
docker build -t scaling-app:latest .

# Run container
docker run -p 8080:8080 scaling-app:latest

# Run with custom memory limits for testing
docker run -p 8080:8080 --memory=512m --cpus=2 scaling-app:latest
```

## Push in Docker Hub

```bash
USERNAME=<docker_io_username>
docker login --username=$USERNAME
docker tag scaling-app:latest docker.io/$USERNAME/scaling-app:latest
docker push docker.io/$USERNAME/scaling-app:latest

## Configuration

Key configuration options in `application.yml`:

```yaml
server:
  port: 8080

management:
  endpoints:
    web:
      exposure:
        include: health,metrics,prometheus
```

## Autoscaling Scenarios

### Memory-based Autoscaling
1. Start with gradual memory allocation
2. Monitor memory usage via `/status` endpoint
3. Test scaling thresholds (e.g., 70%, 80% memory usage)
4. Verify pod/container scaling behavior

### CPU-based Autoscaling
1. Use CPU stress testing with different intensities
2. Monitor CPU utilization via metrics
3. Test various CPU threshold configurations
4. Verify horizontal scaling behavior

### Combined Resource Testing
1. Use combined testing to stress both CPU and memory
2. Test complex autoscaling scenarios
3. Verify scaling decisions under mixed resource pressure

## Monitoring Integration

### Prometheus Metrics
The application exposes standard Spring Boot metrics plus JVM metrics at `/actuator/prometheus`.

### Azure Monitor Integration
For Azure Container Apps, metrics are automatically collected. Key metrics to monitor:
- `jvm.memory.used`
- `jvm.memory.max`
- `system.cpu.usage`
- `process.cpu.usage`

## Container Resource Limits

Configure appropriate resource limits for testing:

```yaml
# Kubernetes
resources:
  limits:
    memory: "1Gi"
    cpu: "1000m"
  requests:
    memory: "256Mi"
    cpu: "250m"

# Azure Container Apps
resources:
  cpu: 1.0
  memory: "1Gi"
```

## Safety Features

- Maximum allocation limits to prevent OOM
- Automatic test duration limits
- Graceful shutdown support
- Input validation on all endpoints
- Comprehensive error handling

Perfect for testing autoscaling behavior in Azure Container Apps, Kubernetes, or any container orchestration platform!

---

## Deployment Demo Environment Variables

```bash
export ACA_ENVIRONMENT=demoacascalers
export ACA_REGION=spaincentral
export ACA_RESOURCE_GROUP=aca-scaler-demo-rg
export ACA_APP_NAME=demoacascalers
export ACA_APP_CPU=0.5
export ACA_APP_MEMORY=1Gi
export ACA_APP_IMAGE=docker.io/$USERNAME/scaling-app:latest
export ACA_APP_SCALE_MIN=1
export ACA_APP_SCALE_MAX=5
```

## Create environment

```bash
az group create --name $ACA_RESOURCE_GROUP --location $ACA_REGION
az containerapp env create \
  --name $ACA_ENVIRONMENT \
  --resource-group $ACA_RESOURCE_GROUP \
  --location $ACA_REGION
az containerapp create \
  --name $ACA_APP_NAME \
  --resource-group $ACA_RESOURCE_GROUP \
  --environment $ACA_ENVIRONMENT \
  --cpu $ACA_APP_CPU \
  --memory $ACA_APP_MEMORY \
  --image $ACA_APP_IMAGE \
  --target-port 8080 \
  --min-replicas $ACA_APP_SCALE_MIN \
  --max-replicas $ACA_APP_SCALE_MAX \
  --ingress external
export ACA_APP_URL=$(az containerapp show --name $ACA_APP_NAME --resource-group $ACA_RESOURCE_GROUP --query properties.configuration.ingress.fqdn -o tsv)
```

## Usage examples with ACA

### Memory Testing
```bash
# Allocate 100MB of memory
curl -X POST "https://$ACA_APP_URL/api/v1/load-test/memory?sizeKb=102400"

# Gradual memory allocation: 900MB target, 50MB increments every 3 seconds
curl -X POST "https://$ACA_APP_URL/api/v1/load-test/memory/gradual?targetMb=900&incrementMb=50&intervalSeconds=3"

# Clear all memory allocations
curl -X DELETE "https://$ACA_APP_URL/api/v1/load-test/memory"
```

### CPU Testing
```bash
# CPU stress for 60 seconds with 4 threads, intensity 8
curl -X POST "https://$ACA_APP_URL/api/v1/load-test/cpu?durationSeconds=60&threads=4&intensity=8"

# Stop CPU stress test
curl -X POST "https://$ACA_APP_URL/api/v1/load-test/cpu/stop"
```

### Combined Testing
```bash
# Combined test: 200MB memory + 120s CPU stress
curl -X POST "https://$ACA_APP_URL/api/v1/load-test/combined?memoryKb=204800&cpuDurationSeconds=120&cpuThreads=4&cpuIntensity=7"

# Stop CPU stress test
curl -X POST "https://$ACA_APP_URL/api/v1/load-test/cpu/stop"
```

### Combined Testing
```bash
# Combined test: 200MB memory + 120s CPU stress
curl -X POST "https://$ACA_APP_URL/api/v1/load-test/combined?memoryKb=204800&cpuDurationSeconds=120&cpuThreads=4&cpuIntensity=7"
```

### Monitoring
```bash
# Check system status
curl -X GET "https://$ACA_APP_URL/api/v1/load-test/status"

# Health check
curl -X GET "https://$ACA_APP_URL/actuator/health"
```

## Add health probes to container app

