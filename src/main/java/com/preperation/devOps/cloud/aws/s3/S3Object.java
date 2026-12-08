package com.preperation.devOps.cloud.aws.s3;

import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.util.Map;

/*
 * =====================================================================================
 *                                  S3 - OBJECT
 * =====================================================================================
 *
 * WHAT IS IT?
 * -----------
 * An OBJECT is the actual piece of data you store in S3 - a file of ANY type (image,
 * video, PDF, JSON, log file, ML model, etc.). S3 treats every object as an opaque
 * blob of bytes; it does not understand or parse the file's content.
 *
 * >>> NOTE ON THIS FILE <<<
 * This file covers what an object IS MADE OF, its limits, and its metadata model.
 * The main() below builds a small in-memory model of an S3 object (key + data +
 * metadata) to make the composition concrete.
 *
 * -------------------------------------------------------------------------------------
 * ANATOMY OF AN S3 OBJECT
 * -------------------------------------------------------------------------------------
 *   An object = Key + Data + Metadata + (VersionId, if versioning is enabled) + ETag.
 *
 *   Example:
 *     Bucket: employee-documents
 *     Object:
 *       Key:       employees/101/profile.jpg
 *       Data:      <actual image bytes>
 *       Metadata:  Content-Type: image/jpeg
 *
 *   1) Object Data   -> the raw bytes of the file itself (0 bytes up to 5 TB).
 *   2) Key           -> the unique identifier of the object within its bucket
 *                        (see ObjectKey.java for the deep dive).
 *   3) Metadata      -> name/value pairs describing the object:
 *        - SYSTEM metadata -> managed/used by S3 itself, e.g. Content-Type,
 *          Content-Length, Last-Modified, Server-Side-Encryption, Storage-Class.
 *        - USER metadata   -> custom key/value pairs YOU attach, prefixed with
 *          "x-amz-meta-" (e.g. x-amz-meta-uploaded-by: alice). Immutable after
 *          upload - to "change" metadata you must re-upload (copy the object
 *          onto itself with new metadata).
 *   4) ETag          -> essentially an MD5 hash of the object's content (for
 *                        non-multipart, non-SSE-KMS uploads) - used to detect
 *                        changes/verify integrity; NOT guaranteed to be an MD5 for
 *                        multipart uploads or when KMS encryption is used.
 *   5) VersionId      -> unique ID of this specific version of the object, only
 *                        present when the bucket has Versioning enabled (see
 *                        Versioning.java).
 *
 * -------------------------------------------------------------------------------------
 * LIMITS (commonly tested numbers)
 * -------------------------------------------------------------------------------------
 *   - Minimum object size : 0 bytes (empty objects are allowed).
 *   - Maximum object size : 5 TB per object.
 *   - Maximum size for a SINGLE PUT (non-multipart) upload : 5 GB.
 *     -> Anything bigger MUST use Multipart Upload (see MultipartUpload.java).
 *   - Object keys can be up to 1,024 bytes long (UTF-8 encoded).
 *
 * -------------------------------------------------------------------------------------
 * COMMON OPERATIONS (via AWS SDK v2, illustrative - needs real credentials/bucket)
 * -------------------------------------------------------------------------------------
 *   S3Client s3 = S3Client.create();
 *
 *   // Upload (PUT)
 *   s3.putObject(
 *       PutObjectRequest.builder()
 *           .bucket("employee-documents")
 *           .key("employees/101/profile.jpg")
 *           .contentType("image/jpeg")
 *           .metadata(Map.of("uploaded-by", "alice"))   // becomes x-amz-meta-uploaded-by
 *           .build(),
 *       RequestBody.fromFile(Path.of("profile.jpg"))
 *   );
 *
 *   // Download (GET)
 *   ResponseInputStream<GetObjectResponse> response = s3.getObject(
 *       GetObjectRequest.builder()
 *           .bucket("employee-documents")
 *           .key("employees/101/profile.jpg")
 *           .build()
 *   );
 *
 *   // Delete
 *   s3.deleteObject(
 *       DeleteObjectRequest.builder()
 *           .bucket("employee-documents")
 *           .key("employees/101/profile.jpg")
 *           .build()
 *   );
 *
 * -------------------------------------------------------------------------------------
 * QUICK Q&A (INTERVIEW)
 * -------------------------------------------------------------------------------------
 * Q1: What does an S3 object consist of?
 *     -> Data (the bytes), a Key (unique identifier), Metadata (system + user), an
 *        ETag, and optionally a VersionId if versioning is enabled.
 * Q2: What is the maximum size of a single S3 object?
 *     -> 5 TB.
 * Q3: What is the maximum size for a single (non-multipart) PUT request?
 *     -> 5 GB - beyond that, you must use Multipart Upload.
 * Q4: Can you edit just the metadata of an object without re-uploading the whole file?
 *     -> You can't "patch" metadata in place; you perform a COPY of the object onto
 *        itself (same bucket/key) with the new metadata - S3 treats this as creating
 *        a new version of the object's metadata (and a new object entirely if
 *        versioning is enabled), not an in-place edit.
 * Q5: What is an ETag and can you always rely on it being an MD5 hash?
 *     -> It's an identifier for a specific version of an object's content - it IS
 *        the MD5 hash for simple uploads, but for multipart uploads or SSE-KMS
 *        encrypted objects it is NOT a straightforward MD5 - don't rely on it for
 *        checksums in those cases; use S3's dedicated checksum features instead.
 * Q6: Does S3 understand the content/structure of the files you store?
 *     -> No - S3 stores objects as opaque byte blobs. Content-Type is just metadata
 *        you (or the SDK) attach; S3 doesn't parse or validate file content.
 *
 * ONE-LINER SUMMARY:
 * An object is simply data + a unique key + metadata (system and user-defined) -
 * S3 never looks inside the bytes; everything useful about the object besides its
 * content lives in its metadata.
 *
 * -------------------------------------------------------------------------------------
 * The main() below models an object's composition in plain Java to make it concrete.
 * =====================================================================================
 */
public class S3Object {

    public static void main(String[] args) {
        String bucket = "employee-documents";
        String key = "employees/101/profile.jpg";
        RequestBody body = RequestBody.fromBytes("fake-image-bytes".getBytes());
        long bodyLength = body.optionalContentLength().orElse(0L);

        // The real request object the AWS SDK sends for a PUT - user metadata keys
        // are plain names here; the SDK/S3 automatically applies the x-amz-meta- prefix.
        PutObjectRequest putRequest = PutObjectRequest.builder()
                .bucket(bucket)
                .key(key)
                .contentType("image/jpeg")
                .contentLength(bodyLength)
                .metadata(Map.of("uploaded-by", "alice"))
                .build();

        GetObjectRequest getRequest = GetObjectRequest.builder()
                .bucket(bucket)
                .key(key)
                .build();

        DeleteObjectRequest deleteRequest = DeleteObjectRequest.builder()
                .bucket(bucket)
                .key(key)
                .build();

        try (S3Client s3 = S3Client.builder().region(Region.AP_SOUTH_1).build()) {
            System.out.println("PutObjectRequest:    " + putRequest);
            System.out.println("Request body length: " + bodyLength + " bytes");
            System.out.println("GetObjectRequest:    " + getRequest);
            System.out.println("DeleteObjectRequest: " + deleteRequest);
            System.out.println("Full S3 URI: s3://" + bucket + "/" + key);
            System.out.println("\n(Client built for region " + s3.serviceClientConfiguration().region()
                    + " - no network call made; this only demonstrates the real SDK request shapes.)");
        }
    }
}
