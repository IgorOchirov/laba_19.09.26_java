package bank.adapters;

import bank.Repository;
import bank.domain.AccountNumber;
import bank.domain.BankAccount;
import bank.ports.AccountRepository;

import java.util.List;
import java.util.Optional;

/**
 * Адаптер, позволяющий использовать существующий generic Repository
 * там, где прикладной слой ожидает AccountRepository.
 */
public class RepositoryAccountAdapter implements AccountRepository {

    private final Repository<AccountNumber, BankAccount> delegate;

    public RepositoryAccountAdapter(Repository<AccountNumber, BankAccount> delegate) {
        if (delegate == null) {
            throw new IllegalArgumentException("Repository must not be null");
        }
        this.delegate = delegate;
    }

    @Override
    public Optional<BankAccount> findById(AccountNumber number) {
        return Optional.ofNullable(delegate.findById(number));
    }

    @Override
    public void save(BankAccount account) {
        delegate.save(account);
    }

    @Override
    public boolean deleteById(AccountNumber number) {
        return delegate.deleteById(number);
    }

    @Override
    public List<BankAccount> findAll() {
        return delegate.findAll();
    }
}
