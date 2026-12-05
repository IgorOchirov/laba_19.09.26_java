package bank;

import bank.domain.*;
import bank.ports.*;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public class TransactionJournal {

    private final List<Transaction> transactions = new ArrayList<>();
    private TransactionIndex index = new TransactionIndex();

    public void add(Transaction transaction) {
        transactions.add(transaction);
        index.add(transaction);
    }

    public List<Transaction> findAll() {
        return new ArrayList<>(transactions);
    }

    public List<Transaction> findByAccount(AccountNumber number) {
        return index.findByAccount(number);
    }

    public void removeRejected() {
        Iterator<Transaction> iterator = transactions.iterator();
        while (iterator.hasNext()) {
            Transaction transaction = iterator.next();
            if (transaction.status() == TransactionStatus.REJECTED) {
                iterator.remove();
            }
        }

        // пересобираем индекс, чтобы он не расходился с журналом
        index = new TransactionIndex();
        for (Transaction transaction : transactions) {
            index.add(transaction);
        }
    }

    public int size() {
        return transactions.size();
    }
}
