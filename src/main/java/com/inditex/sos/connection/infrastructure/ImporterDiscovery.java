package com.inditex.sos.connection.infrastructure;

import com.inditex.sos.config.ConnectionProperties;
import java.util.List;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.auth.credentials.ProfileCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.ecs.EcsClient;
import software.amazon.awssdk.services.ecs.model.Attachment;
import software.amazon.awssdk.services.ecs.model.DescribeTasksRequest;
import software.amazon.awssdk.services.ecs.model.KeyValuePair;
import software.amazon.awssdk.services.ecs.model.ListTasksRequest;
import software.amazon.awssdk.services.ecs.model.Task;

@Component
public class ImporterDiscovery {
    private final ConnectionProperties properties;

    public ImporterDiscovery(ConnectionProperties properties) {
        this.properties = properties;
    }

    public String findPrivateIp(String cluster, String service) {
        try (EcsClient ecs = EcsClient.builder()
                .region(Region.of(properties.getAwsRegion()))
                .credentialsProvider(ProfileCredentialsProvider.create(properties.getAwsProfile()))
                .build()) {
            List<String> taskArns = ecs.listTasks(ListTasksRequest.builder()
                    .cluster(cluster).serviceName(service).build()).taskArns();
            if (taskArns.isEmpty()) {
                throw new DiscoveryException("No hay tasks activas para el Importer configurado");
            }
            List<Task> tasks = ecs.describeTasks(DescribeTasksRequest.builder()
                    .cluster(cluster).tasks(taskArns.get(0)).build()).tasks();
            if (tasks.isEmpty()) {
                throw new DiscoveryException("ECS no devolvio la task del Importer");
            }
            return extractPrivateIp(tasks.get(0));
        } catch (DiscoveryException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new DiscoveryException("No se pudo descubrir el Importer: " + exception.getMessage(), exception);
        }
    }

    private String extractPrivateIp(Task task) {
        return task.attachments().stream()
                .filter(attachment -> "ElasticNetworkInterface".equalsIgnoreCase(attachment.type()))
                .map(Attachment::details)
                .flatMap(List::stream)
                .filter(detail -> "privateIPv4Address".equals(detail.name()))
                .map(KeyValuePair::value)
                .findFirst()
                .orElseThrow(() -> new DiscoveryException("La task del Importer no contiene una IP privada"));
    }

    public static class DiscoveryException extends RuntimeException {
        public DiscoveryException(String message) { super(message); }
        public DiscoveryException(String message, Throwable cause) { super(message, cause); }
    }
}
