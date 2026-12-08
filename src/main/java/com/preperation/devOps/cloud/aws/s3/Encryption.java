package com.preperation.devOps.cloud.aws.s3;

import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutBucketEncryptionRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.ServerSideEncryption;
import software.amazon.awssdk.services.s3.model.ServerSideEncryptionByDefault;
import software.amazon.awssdk.services.s3.model.ServerSideEncryptionConfiguration;
import software.amazon.awssdk.services.s3.model.ServerSideEncryptionRule;

/*
 * =====================================================================================
 *                                S3 - ENCRYPTION
 * =====================================================================================
 *
 * WHAT IS IT?
 * -----------
 * S3 encryption protects data in two distinct dimensions: IN TRANSIT (while moving
 * over the network, via TLS/HTTPS) and AT REST (while stored on disk, via
 * Server-Side or Client-Side encryption). Since 2023, AWS encrypts ALL new objects
 * at rest by DEFAULT (SSE-S3) - encryption is no longer opt-in.
 *
 * >>> NOTE ON THIS FILE <<<
 * This file covers the 4 at-rest encryption options and who manages the key in
 * each. The main() below is a small decision helper based on compliance/key-
 * management requirements.
 *
 * -------------------------------------------------------------------------------------
 * IN TRANSIT vs AT REST (the first distinction interviewers check)
 * -------------------------------------------------------------------------------------
 *   In transit  -> TLS/HTTPS protects data WHILE traveling between client and S3.
 *                  You can enforce it via a bucket policy condition:
 *                  "aws:SecureTransport": "false" -> Deny.
 *   At rest     -> Protects the data WHILE stored on S3's physical disks. This is
 *                  what the 4 SSE options below are about.
 *
 * -------------------------------------------------------------------------------------
 * SERVER-SIDE ENCRYPTION (SSE) OPTIONS - WHO MANAGES THE KEY
 * -------------------------------------------------------------------------------------
 *   SSE-S3 (SSE with Amazon S3-managed keys)        <-- DEFAULT since Jan 2023
 *     - AWS manages the encryption keys ENTIRELY (rotation, storage, protection).
 *     - Uses AES-256. Zero configuration, zero extra cost.
 *     - Least control, simplest to use.
 *
 *   SSE-KMS (SSE with AWS KMS-managed keys)
 *     - Keys are managed via AWS KMS - you get an audit trail (CloudTrail logs every
 *       key USE), fine-grained key policies, and the ability to control/revoke who
 *       can use the key separately from who can access the bucket.
 *     - Incurs ADDITIONAL per-request KMS API charges (a cost consideration at scale).
 *     - Supports a CUSTOMER MANAGED KEY (CMK) - needed when compliance requires you
 *       to control/rotate/disable the key yourself.
 *     - Best for regulated/compliance-heavy workloads (HIPAA, PCI-DSS, etc.).
 *
 *   SSE-C (SSE with Customer-provided keys)
 *     - YOU supply your own encryption key WITH EVERY request (PUT and GET) over
 *       HTTPS; AWS uses it to encrypt/decrypt but does NOT store the key anywhere.
 *     - You are 100% responsible for key storage and management - lose the key, lose
 *       the data permanently (AWS cannot help recover it).
 *     - Rarely used in practice due to the operational burden of key handling.
 *
 *   Client-Side Encryption
 *     - YOU encrypt the data BEFORE it ever leaves your application, using your own
 *       encryption library/key (e.g. AWS Encryption SDK, or a KMS data key fetched
 *       client-side). S3 just stores opaque already-encrypted bytes - it is unaware
 *       any encryption happened at all.
 *     - Maximum control, but you own ALL the complexity (key management, rotation,
 *       encrypting metadata like Content-Type consistently, etc.).
 *
 * -------------------------------------------------------------------------------------
 * COMPARISON TABLE
 * -------------------------------------------------------------------------------------
 *   Option        | Key managed by     | Extra cost | Audit trail | Typical use
 *   ------------- | ------------------- | ---------- | ------------ | ------------------
 *   SSE-S3        | AWS (fully)         | No         | Basic        | Default, general use
 *   SSE-KMS       | AWS KMS (+ your CMK)| Yes (KMS)  | Detailed     | Compliance/regulated
 *   SSE-C         | You (per-request)   | No         | Basic        | Rare, strict custody
 *   Client-Side   | You (before upload) | No (AWS)   | N/A to S3    | Max control, zero trust in S3
 *
 * -------------------------------------------------------------------------------------
 * BUCKET DEFAULT ENCRYPTION
 * -------------------------------------------------------------------------------------
 *   You can set a DEFAULT encryption config on a bucket (SSE-S3 or SSE-KMS) so every
 *   new object is automatically encrypted even if the uploading client specifies
 *   nothing - and you can also use a Bucket Policy to explicitly DENY any PUT that
 *   doesn't specify the required encryption header, enforcing it rather than just
 *   defaulting it.
 *
 * -------------------------------------------------------------------------------------
 * QUICK Q&A (INTERVIEW)
 * -------------------------------------------------------------------------------------
 * Q1: Is S3 data encrypted by default today?
 *     -> Yes - since January 2023, ALL new objects are automatically encrypted at
 *        rest with SSE-S3 by default, with no action required.
 * Q2: SSE-S3 vs SSE-KMS - when would you choose KMS over the default?
 *     -> Choose SSE-KMS when you need an audit trail of every encryption/decryption
 *        key usage (via CloudTrail), fine-grained control over WHO can use the key
 *        (separate from bucket permissions), or a customer-managed key for
 *        compliance/regulatory requirements - at the cost of extra KMS API charges.
 * Q3: What's the risk with SSE-C?
 *     -> You must supply the exact same key on every GET as was used on PUT, and
 *        AWS never stores it - if you lose the key, the data is permanently
 *        unrecoverable, even by AWS support.
 * Q4: How is client-side encryption different from all the SSE options?
 *     -> With SSE-S3/KMS/C, encryption happens ON AWS'S SIDE after the plaintext
 *        reaches S3 (or just before, for SSE-C). With client-side encryption, S3
 *        never sees plaintext at all - your application encrypts before upload,
 *        so even a fully compromised S3/AWS account exposes only ciphertext.
 * Q5: How do you GUARANTEE every object uploaded to a bucket is encrypted a specific
 *     way, not just rely on defaults?
 *     -> Combine bucket default encryption with a bucket policy that explicitly
 *        DENIES any s3:PutObject request missing the required
 *        x-amz-server-side-encryption header - defaults can be bypassed by an
 *        explicit request; an explicit Deny policy cannot.
 * Q6: How do you enforce that data is only ever transferred over HTTPS, never HTTP?
 *     -> A bucket policy statement with Effect: Deny, Condition:
 *        {"Bool": {"aws:SecureTransport": "false"}} on all actions/principals.
 *
 * ONE-LINER SUMMARY:
 * S3 encrypts everything at rest by default (SSE-S3); step up to SSE-KMS for audit/
 * compliance needs, SSE-C or client-side encryption only when you must own the keys
 * yourself - and pair with a bucket policy to ENFORCE, not just default, your choice.
 *
 * -------------------------------------------------------------------------------------
 * The main() below is a small decision helper based on common requirements.
 * =====================================================================================
 */
public class Encryption {

    public static void main(String[] args) {
        String bucket = "my-app-bucket";

        // SSE-S3: the default, zero-config option - just the enum, nothing else needed.
        PutObjectRequest sseS3Request = PutObjectRequest.builder()
                .bucket(bucket).key("docs/report.pdf")
                .serverSideEncryption(ServerSideEncryption.AES256)
                .build();

        // SSE-KMS: needs a customer-managed key ID for audit/compliance control.
        PutObjectRequest sseKmsRequest = PutObjectRequest.builder()
                .bucket(bucket).key("docs/payroll.pdf")
                .serverSideEncryption(ServerSideEncryption.AWS_KMS)
                .ssekmsKeyId("arn:aws:kms:ap-south-1:123456789012:key/demo-key-id")
                .build();

        // SSE-C: the caller supplies the key itself on every request (AWS never stores it).
        PutObjectRequest sseCRequest = PutObjectRequest.builder()
                .bucket(bucket).key("docs/custody-required.pdf")
                .sseCustomerAlgorithm("AES256")
                .sseCustomerKey("base64-encoded-256-bit-key-supplied-by-caller")
                .sseCustomerKeyMD5("md5-of-that-key-for-integrity-check")
                .build();

        // Bucket-level default encryption - applies to every future upload automatically.
        PutBucketEncryptionRequest bucketDefaultEncryption = PutBucketEncryptionRequest.builder()
                .bucket(bucket)
                .serverSideEncryptionConfiguration(ServerSideEncryptionConfiguration.builder()
                        .rules(ServerSideEncryptionRule.builder()
                                .applyServerSideEncryptionByDefault(ServerSideEncryptionByDefault.builder()
                                        .sseAlgorithm(ServerSideEncryption.AWS_KMS)
                                        .kmsMasterKeyID("arn:aws:kms:ap-south-1:123456789012:key/demo-key-id")
                                        .build())
                                .build())
                        .build())
                .build();

        try (S3Client s3 = S3Client.builder().region(Region.AP_SOUTH_1).build()) {
            System.out.println("SSE-S3 PutObjectRequest:  " + sseS3Request);
            System.out.println("\nSSE-KMS PutObjectRequest: " + sseKmsRequest);
            System.out.println("\nSSE-C PutObjectRequest:   " + sseCRequest);
            System.out.println("\nPutBucketEncryptionRequest (bucket default, SSE-KMS):\n  " + bucketDefaultEncryption);
            System.out.println("\n(Client built for region " + s3.serviceClientConfiguration().region() + " - no network call made.)");
        }
    }
}
