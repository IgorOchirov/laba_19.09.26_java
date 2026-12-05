package bank;

import bank.domain.*;
import bank.ports.*;

public record Pair<K, V>(K key, V value) {
}
