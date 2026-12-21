# Contention tests

Release two workers from a barrier against one unit using different order keys. Expect one reservation and one rejection. Repeat with the same key and expect a single order ID. Submit multi-line baskets in opposite SKU order and verify no partial holds survive rejection.

After draining messages, reconcile initial stock against available, held and consumed quantities. Replay release twice and verify the second attempt restores nothing.
