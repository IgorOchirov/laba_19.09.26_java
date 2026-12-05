package bank;

import bank.domain.*;
import bank.ports.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class TransactionIndex {

    private final Map<AccountNumber, List<Transaction>> byAccount = new HashMap<>();

    public void add(Transaction tx) {
        byAccount.computeIfAbsent(tx.account(), number -> new ArrayList<>()).add(tx);
    }

    public List<Transaction> findByAccount(AccountNumber number) {
        List<Transaction> list = byAccount.get(number);
        if (list == null) {
            return new ArrayList<>();
        }
        return new ArrayList<>(list);
    }
}
