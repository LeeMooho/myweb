package shop.mooho.myweb.contracts.notification;
/** Enqueue participates in the caller's database transaction. */
public interface JobQueue { void enqueue(String kind, String payload); }
