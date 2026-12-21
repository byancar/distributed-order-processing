# Two buyers, one unit

Both orders can pass HTTP validation. Inventory reserves with a conditional update inside one transaction.

```sql
UPDATE stock SET available = available - :qty
WHERE sku = :sku AND available >= :qty;
```

The first commit leaves zero. The competing update affects zero rows and must reject the reservation. Lock SKUs in sorted order, combine duplicate lines and roll back all line changes to a savepoint on shortage before recording rejection. Retry deadlocked transactions from the beginning.

Require a unique reservation per order. Release only an active hold once. Orders uses an expected version and state in each update to prevent lost transitions.
