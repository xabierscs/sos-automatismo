package com.inditex.sos.aftersales.orders;

import com.inditex.sos.logs.infrastructure.OperationalLogRepository;
import jakarta.annotation.PreDestroy;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.stereotype.Service;

@Service
public class RepaymentLinkExecutionService {
    private static final Path LOG_ROOT = Path.of("logs", "revivir-pedido", "stripe");
    private static final DateTimeFormatter LOG_DATE = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter LOG_TIME = DateTimeFormatter.ofPattern("HH-mm");
    private static final DateTimeFormatter LOG_FILE_TIME = DateTimeFormatter.ofPattern("HH-mm-ss");
    private final StripeCredentialsProvider credentialsProvider;
    private final StripeRepaymentClient stripeClient;
    private final OperationalLogRepository logRepository;
    private final Map<UUID, RepaymentLinkExecution> executions = new ConcurrentHashMap<>();
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    public RepaymentLinkExecutionService(StripeCredentialsProvider credentialsProvider,
            StripeRepaymentClient stripeClient, OperationalLogRepository logRepository) {
        this.credentialsProvider = credentialsProvider;
        this.stripeClient = stripeClient;
        this.logRepository = logRepository;
    }

    public RepaymentLinkExecution start(List<CreateRepaymentLinksRequest.Order> requestedOrders) {
        LinkedHashMap<String, CreateRepaymentLinksRequest.Order> distinct = new LinkedHashMap<>();
        requestedOrders.forEach(order -> distinct.putIfAbsent(order.order().trim(), order));
        List<CreateRepaymentLinksRequest.Order> orders = List.copyOf(distinct.values());
        RepaymentLinkExecution execution = new RepaymentLinkExecution(orders.size());
        executions.put(execution.id(), execution);
        executor.submit(() -> execute(execution, orders));
        return execution;
    }

    public RepaymentLinkExecution find(UUID id) {
        RepaymentLinkExecution execution = executions.get(id);
        if (execution == null) throw new IllegalArgumentException("Ejecucion de links de repago no encontrada");
        return execution;
    }

    private void execute(RepaymentLinkExecution execution, List<CreateRepaymentLinksRequest.Order> orders) {
        Path logFile = null;
        AtomicLong sequence = new AtomicLong();
        try {
            logFile = createLogFile(execution.id());
            registerLog(logFile);
            log(execution, logFile, sequence, "INFO", "Inicio de ejecucion para " + orders.size() + " pedido(s)", null, null);
            for (int index = 0; index < orders.size(); index++) {
                processOrder(execution, orders.get(index), index, logFile, sequence);
            }
            execution.completed();
            log(execution, logFile, sequence, "INFO", execution.message(), null, null);
        } catch (Exception exception) {
            execution.failed(safeMessage(exception));
            if (logFile != null) log(execution, logFile, sequence, "ERROR", execution.message(), null, null);
        }
    }

    private void processOrder(RepaymentLinkExecution execution, CreateRepaymentLinksRequest.Order order,
            int index, Path logFile, AtomicLong sequence) {
        int base = index * 100 / execution.total();
        int span = 100 / execution.total();
        try {
            StripeCredentialsProvider.StripeCredential credential = credentialsProvider.get(order.store());
            String prefix = execution.id() + "-" + order.order();

            execution.running("CREATING_PRODUCT", label(order, "Creando producto Stripe"), base);
            log(execution, logFile, sequence, "INFO", "Creando producto Stripe", order, credential.market());
            String productId = stripeClient.createProduct(order.order(), credential.token(), prefix + "-product");

            execution.progress("CREATING_PRICE", label(order, "Creando precio Stripe"), base + span / 4);
            log(execution, logFile, sequence, "INFO", "Creando precio Stripe", order, credential.market());
            String priceId = stripeClient.createPrice(productId, order.price_data().value(),
                    order.price_data().currency(), credential.token(), prefix + "-price");

            execution.progress("SETTING_DEFAULT_PRICE", label(order, "Asignando precio al producto"), base + span / 2);
            log(execution, logFile, sequence, "INFO", "Asignando precio por defecto", order, credential.market());
            stripeClient.setDefaultPrice(productId, priceId, credential.token(), prefix + "-default-price");

            execution.progress("CREATING_PAYMENT_LINK", label(order, "Creando link de repago"), base + span * 3 / 4);
            log(execution, logFile, sequence, "INFO", "Creando payment link de un solo uso", order, credential.market());
            String link = stripeClient.createPaymentLink(priceId, order.store() == 11719,
                    credential.token(), prefix + "-payment-link");
            execution.addResult(new RepaymentLinkExecution.OrderResult(order.order(), order.store(), true, link, null));
            log(execution, logFile, sequence, "INFO", "Link de repago creado", order, credential.market());
        } catch (Exception exception) {
            String message = safeMessage(exception);
            execution.addResult(new RepaymentLinkExecution.OrderResult(order.order(), order.store(), false, null, message));
            log(execution, logFile, sequence, "ERROR", message, order, null);
        }
    }

    private void log(RepaymentLinkExecution execution, Path file, AtomicLong sequence, String level,
            String message, CreateRepaymentLinksRequest.Order order, String market) {
        Map<String, List<String>> identifiers = order == null ? Map.of() : Map.of(
                "ORDER_ID", List.of(order.order()), "STORE_ID", List.of(String.valueOf(order.store())));
        List<String> scopes = market == null ? List.of() : List.of(market);
        logRepository.append(logId(file), sequence.incrementAndGet(), Instant.now(), level, message, identifiers, scopes);
    }

    private static Path createLogFile(UUID executionId) {
        LocalDateTime now = LocalDateTime.now();
        Path dayRoot = LOG_ROOT.resolve(now.format(LOG_DATE));
        Path directory = dayRoot.resolve(now.format(LOG_TIME) + "-" + executionId.toString().substring(0, 8));
        return directory.resolve(now.format(LOG_FILE_TIME) + "-repayment-link.jsonl");
    }
    private void registerLog(Path file) {
        Path relative = LOG_ROOT.relativize(file);
        logRepository.create(logId(file), "revivir-pedido", "stripe", relative.getName(0).toString(),
                file.getFileName().toString(), "STRIPE_REPAYMENT_LINK", List.of(), Instant.now());
    }
    private static String logId(Path path) {
        String value = path.toString().replace('\\', '/');
        return value.startsWith("logs/") ? value.substring(5) : value;
    }
    private static String label(CreateRepaymentLinksRequest.Order order, String action) {
        return action + " (" + order.order() + ")";
    }
    private static String safeMessage(Exception exception) {
        return exception.getMessage() == null || exception.getMessage().isBlank()
                ? exception.getClass().getSimpleName() : exception.getMessage();
    }
    @PreDestroy void close() { executor.shutdownNow(); }
}
