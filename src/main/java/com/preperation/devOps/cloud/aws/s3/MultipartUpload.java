package com.preperation.devOps.cloud.aws.s3;

import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CompleteMultipartUploadRequest;
import software.amazon.awssdk.services.s3.model.CompletedMultipartUpload;
import software.amazon.awssdk.services.s3.model.CompletedPart;
import software.amazon.awssdk.services.s3.model.CreateMultipartUploadRequest;
import software.amazon.awssdk.services.s3.model.UploadPartRequest;

import java.util.ArrayList;
import java.util.List;

/*
 * =====================================================================================
 *                              S3 - MULTIPART UPLOAD
 * =====================================================================================
 *
 * WHAT IS IT?
 * -----------
 * Multipart Upload splits a LARGE object into smaller PARTS, uploads them
 * independently (in parallel, and even out of order), and then tells S3 to
 * assemble them into one final object. Essential for large files, unreliable
 * networks, and performance.
 *
 * >>> NOTE ON THIS FILE <<<
 * This file covers when/why to use it, the 3-step API lifecycle, and the sizing
 * rules. The main() below simulates splitting a file into parts and computing
 * byte-range boundaries, the way you'd do before uploading each part.
 *
 * -------------------------------------------------------------------------------------
 * WHY USE MULTIPART UPLOAD?
 * -------------------------------------------------------------------------------------
 *   - MANDATORY for objects > 5 GB (S3's hard limit for a single PUT request).
 *   - RECOMMENDED by AWS for any object > 100 MB, even though not strictly required.
 *   - Upload parts in PARALLEL -> dramatically faster for large files.
 *   - RESILIENCE -> if one part fails (e.g. network blip), only THAT part needs to
 *     be retried, not the entire file from scratch.
 *   - Can start uploading BEFORE you know the final object size (streaming scenarios).
 *
 * -------------------------------------------------------------------------------------
 * THE 3-STEP LIFECYCLE (must-know for interviews)
 * -------------------------------------------------------------------------------------
 *   1) INITIATE   -> CreateMultipartUpload -> S3 returns an UploadId.
 *   2) UPLOAD PARTS -> UploadPart (bucket, key, uploadId, partNumber, bytes) for
 *      each chunk -> S3 returns an ETag per part. The CALLER must track
 *      (partNumber, eTag) pairs for every part - needed in step 3.
 *   3) COMPLETE or ABORT:
 *        - CompleteMultipartUpload (uploadId + the list of partNumber/eTag pairs,
 *          IN ORDER) -> S3 assembles the final object; parts become visible as ONE
 *          object only now, not incrementally.
 *        - AbortMultipartUpload -> cancels, and S3 deletes all uploaded parts (you
 *          are billed for storage of uploaded-but-not-completed parts until this
 *          happens - a common hidden cost if you forget to clean these up!).
 *
 * -------------------------------------------------------------------------------------
 * PART SIZING RULES
 * -------------------------------------------------------------------------------------
 *   - Minimum part size : 5 MB (EXCEPT the very last part, which can be smaller).
 *   - Maximum part size : 5 GB.
 *   - Maximum number of parts : 10,000 per upload.
 *   - Maximum total object size via multipart : 5 TB.
 *   -> With a 10,000-part ceiling, part size must scale with file size (e.g. a 5 TB
 *      file needs parts close to the 5 GB maximum to fit within 10,000 parts).
 *
 * -------------------------------------------------------------------------------------
 * LEFTOVER PARTS - A REAL COST TRAP
 * -------------------------------------------------------------------------------------
 *   If an upload is never completed or aborted (app crash, network failure), the
 *   uploaded parts STILL SIT IN THE BUCKET consuming storage and incurring cost,
 *   invisible in a normal object listing. Mitigate with a LIFECYCLE RULE that auto-
 *   aborts incomplete multipart uploads after N days
 *   (AbortIncompleteMultipartUpload action).
 *
 * -------------------------------------------------------------------------------------
 * AWS SDK v2 EXAMPLE (illustrative - the SDK's S3TransferManager does all of this
 * automatically; shown here manually to make the 3-step lifecycle concrete)
 * -------------------------------------------------------------------------------------
 *   S3Client s3 = S3Client.create();
 *
 *   // 1) Initiate
 *   String uploadId = s3.createMultipartUpload(
 *       CreateMultipartUploadRequest.builder().bucket(bucket).key(key).build()
 *   ).uploadId();
 *
 *   // 2) Upload each part, collecting (partNumber, eTag)
 *   List<CompletedPart> completedParts = new ArrayList<>();
 *   for (int partNumber = 1; partNumber <= totalParts; partNumber++) {
 *       UploadPartResponse response = s3.uploadPart(
 *           UploadPartRequest.builder()
 *               .bucket(bucket).key(key).uploadId(uploadId).partNumber(partNumber)
 *               .build(),
 *           RequestBody.fromByteBuffer(partBytes)
 *       );
 *       completedParts.add(CompletedPart.builder()
 *               .partNumber(partNumber).eTag(response.eTag()).build());
 *   }
 *
 *   // 3) Complete
 *   s3.completeMultipartUpload(
 *       CompleteMultipartUploadRequest.builder()
 *           .bucket(bucket).key(key).uploadId(uploadId)
 *           .multipartUpload(CompletedMultipartUpload.builder().parts(completedParts).build())
 *           .build()
 *   );
 *
 *   // EASIER in practice - let the high-level TransferManager handle chunking/parallelism:
 *   S3TransferManager tm = S3TransferManager.create();
 *   tm.uploadFile(UploadFileRequest.builder()
 *       .putObjectRequest(b -> b.bucket(bucket).key(key))
 *       .source(Paths.get("big-video.mp4"))
 *       .build()
 *   ).completionFuture().join();
 *
 * -------------------------------------------------------------------------------------
 * QUICK Q&A (INTERVIEW)
 * -------------------------------------------------------------------------------------
 * Q1: When is Multipart Upload required vs merely recommended?
 *     -> Required for any object over 5 GB (hard limit on a single PUT). AWS
 *        recommends it for anything over 100 MB for speed/resilience, even though
 *        not mandatory below 5 GB.
 * Q2: What are the 3 API steps of a multipart upload?
 *     -> Initiate (get an UploadId) -> Upload Part (per chunk, get an ETag each) ->
 *        Complete (submit ordered part/ETag list) or Abort.
 *     Complete (submit ordered part/ETag list) or Abort.
 * Q3: What's the minimum part size, and is there an exception?
 *     -> 5 MB minimum, EXCEPT the final part of the upload, which may be smaller.
 * Q4: What happens if you never call Complete or Abort on a multipart upload?
 *     -> The uploaded parts remain in the bucket, consuming storage and costing
 *        money, invisible in a standard object listing - a real-world cost leak
 *        mitigated with a lifecycle rule that auto-aborts stale incomplete uploads.
 * Q5: Can parts be uploaded out of order or in parallel?
 *     -> Yes - parts are uploaded independently and can be sent in parallel/any
 *        order; S3 reassembles them correctly based on partNumber during Complete.
 * Q6: Would you implement multipart upload manually, or use a library feature?
 *     -> In practice, use the AWS SDK's S3TransferManager (or CLI's `aws s3 cp`,
 *        which does this automatically) - it handles chunking, parallelism, and
 *        retries; you'd only hand-roll the 3-step API for custom streaming needs.
 *
 * ONE-LINER SUMMARY:
 * Multipart upload breaks a large object into 5MB-5GB parts, uploads them
 * independently (in parallel, for speed and resilience), then assembles them with a
 * final Complete call - mandatory above 5 GB, recommended above 100 MB.
 *
 * -------------------------------------------------------------------------------------
 * The main() below computes part boundaries for a hypothetical large file.
 * =====================================================================================
 */
public class MultipartUpload {

    record PartRange(int partNumber, long startByte, long endByteInclusive) { }

    public static void main(String[] args) {
        String bucket = "my-app-bucket";
        String key = "videos/demo.mp4";
        long fileSizeBytes = 23L * 1024 * 1024;   // 23 MB demo file
        long partSizeBytes = 5L * 1024 * 1024;    // 5 MB minimum part size

        // S3 has no API to compute part boundaries for you - TransferManager does this
        // internally, but the manual 3-step API (shown below) requires the caller to.
        List<PartRange> parts = splitIntoParts(fileSizeBytes, partSizeBytes);

        try (S3Client s3 = S3Client.builder().region(Region.AP_SOUTH_1).build()) {
            // Step 1: Initiate - the real request that returns an UploadId (not called here).
            CreateMultipartUploadRequest createRequest = CreateMultipartUploadRequest.builder()
                    .bucket(bucket)
                    .key(key)
                    .build();
            System.out.println("Step 1 - CreateMultipartUploadRequest: " + createRequest);

            // No network call is made, so we don't have a real UploadId back from S3 -
            // fabricate one purely so the rest of the demo can build valid-looking requests.
            String uploadId = "demo-upload-id-not-a-real-aws-value";

            // Step 2: Upload each part - the real request shape per chunk.
            List<CompletedPart> completedParts = new ArrayList<>();
            System.out.println("\nStep 2 - UploadPartRequest per part:");
            for (PartRange part : parts) {
                long partLength = part.endByteInclusive() - part.startByte() + 1;
                UploadPartRequest uploadPartRequest = UploadPartRequest.builder()
                        .bucket(bucket)
                        .key(key)
                        .uploadId(uploadId)
                        .partNumber(part.partNumber())
                        .build();
                System.out.printf("  Part %d (%d bytes): %s%n", part.partNumber(), partLength, uploadPartRequest);

                // Each real UploadPart call returns an ETag - fabricated here since we don't call AWS.
                completedParts.add(CompletedPart.builder()
                        .partNumber(part.partNumber())
                        .eTag("etag-part-" + part.partNumber())
                        .build());
            }

            // Step 3a: Complete - assembles the object from the completed parts, in order.
            CompleteMultipartUploadRequest completeRequest = CompleteMultipartUploadRequest.builder()
                    .bucket(bucket)
                    .key(key)
                    .uploadId(uploadId)
                    .multipartUpload(CompletedMultipartUpload.builder().parts(completedParts).build())
                    .build();
            System.out.println("\nStep 3 - CompleteMultipartUploadRequest: " + completeRequest);

            System.out.println("\nTotal parts: " + parts.size()
                    + " | Client built for region " + s3.serviceClientConfiguration().region() + " - no network call made.");
        }
    }

    private static List<PartRange> splitIntoParts(long fileSizeBytes, long partSizeBytes) {
        List<PartRange> parts = new ArrayList<>();
        int partNumber = 1;
        long offset = 0;
        while (offset < fileSizeBytes) {
            long end = Math.min(offset + partSizeBytes, fileSizeBytes) - 1;
            parts.add(new PartRange(partNumber++, offset, end));
            offset = end + 1;
        }
        return parts;
    }
}
