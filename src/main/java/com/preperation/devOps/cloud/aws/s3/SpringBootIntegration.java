package com.preperation.devOps.cloud.aws.s3;

import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

import java.time.Duration;

/*
 * =====================================================================================
 *                        S3 - SPRING BOOT INTEGRATION
 * =====================================================================================
 *
 * WHAT IS IT?
 * -----------
 * How a typical Spring Boot application talks to S3 in production: where the
 * S3Client bean lives, how credentials/region are supplied, and the architectural
 * choice between routing file BYTES through your server vs. letting the client
 * talk to S3 directly via presigned URLs.
 *
 * >>> NOTE ON THIS FILE <<<
 * This is the RECOMMENDED ARCHITECTURE and common corrections to a naive first pass
 * at S3 + Spring Boot integration. Code below uses AWS SDK v2
 * (software.amazon.awssdk:s3 - already a dependency in this project's pom.xml).
 *
 * -------------------------------------------------------------------------------------
 * RECOMMENDED ARCHITECTURE (layered, like any other Spring Boot integration)
 * -------------------------------------------------------------------------------------
 *   Controller  -> accepts the HTTP request (MultipartFile, or just metadata for a
 *                  presigned-URL flow); NEVER talks to S3Client directly.
 *   Service     -> holds business logic + the S3Client/S3Presigner dependency;
 *                  builds requests, handles exceptions, decides storage keys.
 *   Config      -> a @Configuration class owns the S3Client/S3Presigner @Bean
 *                  definitions (region, credentials provider) - created ONCE,
 *                  reused everywhere (S3Client is thread-safe and expensive to
 *                  recreate per-request).
 *   Repository  -> (optional) only if you also persist object METADATA (key, owner,
 *                  content-type, upload timestamp) in a real database - S3 itself
 *                  is not queryable like a DB.
 *
 * -------------------------------------------------------------------------------------
 * 1) CONFIGURATION - the S3Client bean (created once, not per-request)
 * -------------------------------------------------------------------------------------
 *   @Configuration
 *   public class S3Config {
 *       @Bean
 *       public S3Client s3Client(@Value("${aws.region}") String region) {
 *           return S3Client.builder()
 *                   .region(Region.of(region))
 *                   // DO NOT hardcode access keys. Let the SDK's DEFAULT credential
 *                   // chain resolve them: env vars -> ~/.aws/credentials -> an IAM
 *                   // Role attached to the EC2/ECS/Lambda the app runs on (preferred
 *                   // in production - no long-lived keys to leak at all).
 *                   .credentialsProvider(DefaultCredentialsProvider.create())
 *                   .build();
 *       }
 *
 *       @Bean
 *       public S3Presigner s3Presigner(@Value("${aws.region}") String region) {
 *           return S3Presigner.builder().region(Region.of(region)).build();
 *       }
 *   }
 *
 *   application.yml:
 *     aws:
 *       region: ap-south-1
 *       s3:
 *         bucket: my-app-bucket
 *
 * -------------------------------------------------------------------------------------
 * 2) SERVICE LAYER - typical operations
 * -------------------------------------------------------------------------------------
 *   @Service
 *   @RequiredArgsConstructor
 *   public class FileStorageService {
 *       private final S3Client s3Client;
 *       private final S3Presigner s3Presigner;
 *
 *       @Value("${aws.s3.bucket}")
 *       private String bucket;
 *
 *       public String upload(MultipartFile file, String keyPrefix) throws IOException {
 *           String key = keyPrefix + "/" + UUID.randomUUID() + "-" + file.getOriginalFilename();
 *           s3Client.putObject(
 *               PutObjectRequest.builder()
 *                   .bucket(bucket)
 *                   .key(key)
 *                   .contentType(file.getContentType())
 *                   .build(),
 *               RequestBody.fromInputStream(file.getInputStream(), file.getSize())
 *           );
 *           return key;
 *       }
 *
 *       public InputStream download(String key) {
 *           return s3Client.getObject(GetObjectRequest.builder().bucket(bucket).key(key).build());
 *       }
 *
 *       public URL generatePresignedUploadUrl(String key, Duration expiry) {
 *           PresignedPutObjectRequest presigned = s3Presigner.presignPutObject(
 *               PutObjectPresignRequest.builder()
 *                   .signatureDuration(expiry)
 *                   .putObjectRequest(b -> b.bucket(bucket).key(key))
 *                   .build()
 *           );
 *           return presigned.url();
 *       }
 *   }
 *
 * -------------------------------------------------------------------------------------
 * 3) CONTROLLER LAYER - thin, delegates to the service
 * -------------------------------------------------------------------------------------
 *   @RestController
 *   @RequestMapping("/files")
 *   @RequiredArgsConstructor
 *   public class FileController {
 *       private final FileStorageService fileStorageService;
 *
 *       @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
 *       public ResponseEntity<String> upload(@RequestParam MultipartFile file) throws IOException {
 *           return ResponseEntity.ok(fileStorageService.upload(file, "uploads"));
 *       }
 *
 *       @GetMapping("/presigned-upload-url")
 *       public ResponseEntity<URL> presignedUploadUrl(@RequestParam String fileName) {
 *           String key = "uploads/" + UUID.randomUUID() + "-" + fileName;
 *           return ResponseEntity.ok(
 *               fileStorageService.generatePresignedUploadUrl(key, Duration.ofMinutes(10))
 *           );
 *       }
 *   }
 *
 * -------------------------------------------------------------------------------------
 * ARCHITECTURE CHOICE: ROUTE BYTES THROUGH THE SERVER vs PRESIGNED URL (direct-to-S3)
 * -------------------------------------------------------------------------------------
 *   Through-server upload (Controller receives MultipartFile, forwards to S3)
 *     + Simpler to reason about; server can validate/scan content before storing.
 *     - Server CPU/memory/bandwidth is consumed by every file transfer; doesn't
 *       scale well for large files or high upload volume; doubles network hops.
 *
 *   Presigned URL (client uploads/downloads DIRECTLY to/from S3)
 *     + Server never touches the file bytes at all - massively more scalable,
 *       lower latency for the client, lower server cost.
 *     - Harder to validate content before it lands in S3 (mitigate with S3 Event
 *       Notifications -> Lambda, which can scan/reject AFTER upload); the server
 *       must still issue a short-lived, narrowly-scoped presigned URL per request
 *       so random internet users can't just upload anywhere, anytime.
 *   -> RECOMMENDED for most production systems handling large files/high volume:
 *      use presigned URLs for the actual transfer, and only route small
 *      metadata/validation requests through your Spring Boot API.
 *
 * -------------------------------------------------------------------------------------
 * COMMON MISTAKES THIS CORRECTS
 * -------------------------------------------------------------------------------------
 *   - Hardcoding AWS access keys in application.yml / source code -> use IAM Roles
 *     (on EC2/ECS/EKS/Lambda) or the default credential provider chain instead;
 *     never commit long-lived credentials.
 *   - Creating a NEW S3Client per request -> expensive (TCP/TLS setup) and wasteful;
 *     always a singleton @Bean.
 *   - Loading the entire file into a byte[] in memory before uploading -> stream it
 *     (RequestBody.fromInputStream with a known content length, or use
 *     S3TransferManager for large files) to avoid OutOfMemoryError on big uploads.
 *   - Using a single PutObject call for files that could exceed 100MB-5GB -> use
 *     Multipart Upload / S3TransferManager instead (see MultipartUpload.java).
 *   - Making the bucket public to "simplify" serving files -> keep Block Public
 *     Access ON and serve content via presigned URLs or CloudFront + Origin Access
 *     Control instead.
 *   - Forgetting to set Content-Type on upload -> browsers/clients may mishandle
 *     the file (e.g. download instead of inline-render) without it.
 *
 * -------------------------------------------------------------------------------------
 * QUICK Q&A (INTERVIEW)
 * -------------------------------------------------------------------------------------
 * Q1: Where should AWS credentials come from in a Spring Boot app deployed on AWS?
 *     -> Never hardcoded - use the SDK's default credential provider chain, which
 *        picks up an IAM Role attached to the EC2 instance/ECS task/Lambda
 *        automatically; this means no secret ever needs to be stored or rotated
 *        manually.
 * Q2: Why should the S3Client be a singleton Spring bean instead of created per request?
 *     -> It's thread-safe and expensive to construct (connection pool, TLS setup) -
 *        creating one per request wastes resources and hurts latency under load.
 * Q3: How would you let users upload large video files without overloading your
 *     application server?
 *     -> Generate a presigned URL (or presigned POST, or use S3 Multipart Upload
 *        through TransferManager for very large files) so the browser/client
 *        uploads directly to S3 - your server's bandwidth/memory is never in the
 *        upload's data path.
 * Q4: How do you validate/scan a file for malware when clients upload directly via
 *     presigned URLs, bypassing your server?
 *     -> Configure an S3 Event Notification (on ObjectCreated) that triggers a
 *        Lambda function to scan/validate the object AFTER it lands, and quarantine
 *        or delete it if it fails checks - validation shifts from "before storage"
 *        to "immediately after," which is the standard trade-off of this pattern.
 * Q5: What's the risk of loading an uploaded MultipartFile fully into memory before
 *     calling S3 PutObject?
 *     -> Large concurrent uploads can exhaust heap memory (OutOfMemoryError) - stream
 *        the file's InputStream directly to S3 instead of buffering it entirely.
 * Q6: How would you serve images stored in a private S3 bucket to end users without
 *     making the bucket public?
 *     -> Either generate short-lived presigned GET URLs per request, or put
 *        CloudFront in front of the bucket using Origin Access Control (OAC) so
 *        CloudFront can read the private bucket while the bucket itself stays fully
 *        non-public.
 *
 * ONE-LINER SUMMARY:
 * Keep S3Client/S3Presigner as singleton beans using IAM-role-based credentials,
 * push large/high-volume file transfers to presigned URLs instead of routing bytes
 * through your server, and validate asynchronously via S3 Event Notifications when
 * you can't validate before upload.
 * =====================================================================================
 */
public class SpringBootIntegration {

    public static void main(String[] args) {
        // Generating a presigned URL is a LOCAL, client-side SigV4 signing operation -
        // it never contacts AWS - so it's safe to actually run here with obviously-fake
        // demo credentials, exactly the same call the FileStorageService.generatePresignedUploadUrl()
        // method in the comment above makes with real IAM-role-backed credentials.
        StaticCredentialsProvider demoCredentials = StaticCredentialsProvider.create(
                AwsBasicCredentials.create("DEMO_ACCESS_KEY_ID", "DEMO_SECRET_ACCESS_KEY"));

        try (S3Presigner presigner = S3Presigner.builder()
                .region(Region.AP_SOUTH_1)
                .credentialsProvider(demoCredentials)
                .build()) {

            PresignedPutObjectRequest presigned = presigner.presignPutObject(
                    PutObjectPresignRequest.builder()
                            .signatureDuration(Duration.ofMinutes(10))
                            .putObjectRequest(PutObjectRequest.builder()
                                    .bucket("my-app-bucket")
                                    .key("uploads/" + java.util.UUID.randomUUID() + "-demo.jpg")
                                    .build())
                            .build());

            System.out.println("== Presigned PUT URL a client could upload directly to (server never touches the bytes) ==");
            System.out.println(presigned.url());
            System.out.println("Expires at: " + presigned.expiration());
        }
    }
}
