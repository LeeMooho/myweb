package shop.mooho.myweb.contracts.storage;

public interface ObjectStore {
    void put(String key, byte[] bytes, String contentType);
    byte[] get(String key);
    void delete(String key);
    boolean ready();
}
