# Publication and delivery

Commit each transition and its outgoing records together. A relay polls unpublished rows in aggregate order, sends to Kafka and marks them published after acknowledgement. A crash between acknowledgement and marking can publish twice.

Consumers insert a unique (consumer, event ID) receipt, apply the transition and append outgoing records in one transaction. Commit offsets afterward. A duplicate receipt skips business effects. Shipping persists a pending job before contacting the carrier outside the database transaction.
