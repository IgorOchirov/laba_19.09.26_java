package bank.concurrent.pool;

import java.util.Objects;

/**
 * Итог обработки одной заявки. Для каждой принятой заявки создаётся ровно
 * один такой объект.
 *
 * @param requestId       идентификатор исходной заявки
 * @param status          SUCCESS / REJECTED / ERROR
 * @param rejectionReason причина REJECTED (BUSINESS или OVERLOAD), иначе null
 * @param message         человекочитаемое пояснение
 * @param workerThread    имя потока, выполнившего задачу; пусто для перегрузки
 */
public record TransferResult(
        String requestId,
        RequestStatus status,
        RejectionReason rejectionReason,
        String message,
        String workerThread) {

    public TransferResult {
        if (requestId == null || requestId.isBlank()) {
            throw new IllegalArgumentException("Request id must not be blank");
        }
        Objects.requireNonNull(status, "Status must not be null");
        if (status == RequestStatus.REJECTED && rejectionReason == null) {
            throw new IllegalArgumentException(
                    "Rejected result must have a rejection reason");
        }
        if (status != RequestStatus.REJECTED && rejectionReason != null) {
            throw new IllegalArgumentException(
                    "Only rejected result may have a rejection reason");
        }
        message = message == null ? "" : message;
        workerThread = workerThread == null ? "" : workerThread;
    }

    public static TransferResult success(String requestId, String message) {
        return new TransferResult(
                requestId,
                RequestStatus.SUCCESS,
                null,
                message,
                "");
    }

    public static TransferResult businessRejected(String requestId, String message) {
        return new TransferResult(
                requestId,
                RequestStatus.REJECTED,
                RejectionReason.BUSINESS,
                message,
                "");
    }

    public static TransferResult overloadRejected(String requestId, String message) {
        return new TransferResult(
                requestId,
                RequestStatus.REJECTED,
                RejectionReason.OVERLOAD,
                message,
                "");
    }

    public static TransferResult error(String requestId, String message) {
        return new TransferResult(
                requestId,
                RequestStatus.ERROR,
                null,
                message,
                "");
    }

    public TransferResult withWorkerThread(String worker) {
        return new TransferResult(
                requestId,
                status,
                rejectionReason,
                message,
                worker);
    }

    public boolean success() {
        return status == RequestStatus.SUCCESS;
    }

    public boolean businessRejected() {
        return status == RequestStatus.REJECTED
                && rejectionReason == RejectionReason.BUSINESS;
    }

    public boolean overloadRejected() {
        return status == RequestStatus.REJECTED
                && rejectionReason == RejectionReason.OVERLOAD;
    }

    public boolean technicalError() {
        return status == RequestStatus.ERROR;
    }
}
