package shop.mooho.myweb.contracts.attachment;
public record FileInfo(String id, String originalName, String contentType, long size, String downloadUrl, String previewUrl) {}
