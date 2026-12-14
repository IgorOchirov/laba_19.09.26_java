package bank.concurrent.pool;

import bank.concurrent.MoneyFormat;

/**
 * Объединённый отчёт из двух независимых частей. Если хотя бы одна часть
 * недоступна, отчёт явно помечается как неполный.
 */
public record CombinedReport(
        ReportPart<ExecutionStatistics> statistics,
        ReportPart<BankSnapshot> bank) {

    public boolean complete() {
        return statistics.present() && bank.present();
    }

    public String format() {
        StringBuilder text = new StringBuilder();
        text.append("=== ASYNC COMBINED REPORT ===").append(System.lineSeparator());

        if (statistics.present()) {
            ExecutionStatistics stats = statistics.value();
            text.append("Statistics:").append(System.lineSeparator());
            text.append("  received=").append(stats.received())
                    .append(" submitted=").append(stats.submitted())
                    .append(" completed=").append(stats.completed())
                    .append(" pending=").append(stats.pending())
                    .append(System.lineSeparator());
            text.append("  success=").append(stats.success())
                    .append(" businessRejected=").append(stats.businessRejected())
                    .append(" errors=").append(stats.technicalErrors())
                    .append(" overloadRejected=").append(stats.overloadRejected())
                    .append(System.lineSeparator());
            text.append("  uniqueWorkers=").append(stats.uniqueWorkerThreads())
                    .append(" peakPending=").append(stats.peakPending())
                    .append(" duration=").append(stats.durationMillis())
                    .append(" ms").append(System.lineSeparator());
        } else {
            text.append("Statistics: UNAVAILABLE (")
                    .append(statistics.errorOrEmpty())
                    .append(')').append(System.lineSeparator());
        }

        if (bank.present()) {
            BankSnapshot snapshot = bank.value();
            text.append("Bank snapshot:").append(System.lineSeparator());
            text.append("  accounts=").append(snapshot.accountCount())
                    .append(" total=")
                    .append(MoneyFormat.format(snapshot.totalBalance()))
                    .append(System.lineSeparator());
            for (AccountBalance account : snapshot.accounts()) {
                text.append("  ").append(account.number().value())
                        .append(" ").append(account.owner())
                        .append(": ")
                        .append(MoneyFormat.format(account.balance()))
                        .append(System.lineSeparator());
            }
        } else {
            text.append("Bank snapshot: UNAVAILABLE (")
                    .append(bank.errorOrEmpty())
                    .append(')').append(System.lineSeparator());
        }

        if (!complete()) {
            text.append("REPORT IS INCOMPLETE: one of the sources failed")
                    .append(System.lineSeparator());
        }
        return text.toString();
    }

    public static CombinedReport failed(String reason) {
        return new CombinedReport(
                ReportPart.failure(reason),
                ReportPart.failure(reason));
    }
}
