package kg.ecla.techmarket.service;

import java.nio.file.Path;
import java.util.List;

/**
 * A chosen backup that passed every check and can now be restored. It is a private copy, so the user confirms and
 * gets exactly what was checked, even if the chosen file changes or its drive is removed meanwhile.
 * {@link BackupService#restore} uses it up; if the user cancels, {@link #close()} deletes it.
 */
public final class StagedBackup implements AutoCloseable {

    private final String name;
    private final TemporaryDatabase copy;
    private final List<String> accounts;
    private final int products;
    private final int customers;
    private final int orders;

    StagedBackup(String name, TemporaryDatabase copy, List<String> accounts, int products, int customers, int orders) {
        this.name = name;
        this.copy = copy;
        this.accounts = List.copyOf(accounts);
        this.products = products;
        this.customers = customers;
        this.orders = orders;
    }

    /** The name of the file the user chose. */
    public String name() {
        return name;
    }

    /** The accounts that can sign in after the restore: one, or several in a backup from an early version. */
    public List<String> accounts() {
        return accounts;
    }

    public int products() {
        return products;
    }

    public int customers() {
        return customers;
    }

    public int orders() {
        return orders;
    }

    Path file() {
        return copy.file();
    }

    @Override
    public void close() {
        copy.close();
    }
}
