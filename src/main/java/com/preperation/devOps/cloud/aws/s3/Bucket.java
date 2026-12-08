package com.preperation.devOps.cloud.aws.s3;

import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.BucketLocationConstraint;
import software.amazon.awssdk.services.s3.model.CreateBucketConfiguration;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;

/*
 * =====================================================================================
 *                                  S3 - BUCKET
 * =====================================================================================
 *
 * WHAT IS IT?
 * -----------
 * A BUCKET is the top-level CONTAINER in S3 used to store OBJECTS (files). Every object you upload must live inside exactly
 * one bucket. Think of it as the "namespace/root" for your data, NOT a folder in a traditional filesystem sense.
 * >>> NOTE ON THIS FILE <<<
 * This file covers bucket fundamentals, naming rules, and the "flat namespace, no real
 * folders" mental model that trips most people up. The main() below validates a few
 * bucket names against the real AWS naming rules so you can SEE why some fail.
 *
 * -------------------------------------------------------------------------------------
 * MENTAL MODEL - "FOLDERS" ARE AN ILLUSION
 * -------------------------------------------------------------------------------------
 *   my-application-bucket
 *       |--- profile.jpg
 *       |--- resume.pdf
 *       |--- documents/
 *       |       |--- invoice.pdf
 *       |--- videos/
 *               |--- demo.mp4
 *
 * S3 is a FLAT KEY-VALUE store, not a hierarchical filesystem. The object above "documents/invoice.pdf" is really ONE object
 * whose KEY happens to contain a "/".
 * The AWS Console/CLI just RENDER keys with "/" as if they were nested folders for convenience - there is no real
 * directory object underneath (older SDKs let you create a 0-byte "folder marker" object, but it's cosmetic only).
 * -------------------------------------------------------------------------------------
 * KEY FACTS ABOUT BUCKETS
 * -------------------------------------------------------------------------------------
 *   - Bucket names must be GLOBALLY UNIQUE across ALL of AWS (within a partition),
 *     not just unique to your account - so common names are usually already taken.
 *   - A bucket is created in ONE specific AWS REGION, chosen at creation time, and
 *     (with rare legacy exceptions) cannot be changed afterward - data residency/latency decisions happen here.
 *   - A bucket can hold an UNLIMITED number of objects, with virtually unlimited total
 *     storage - S3 scales automatically, no capacity planning needed.
 *   - By default, an AWS account can have up to 100 buckets (soft limit, raisable to up to 1,000 via a service quota increase request).
 *   - Buckets are NOT nested - you cannot create a bucket inside another bucket.
 *
 * -------------------------------------------------------------------------------------
 * BUCKET NAMING RULES (frequently tested with tricky examples)
 * -------------------------------------------------------------------------------------
 *   - 3 to 63 characters long.
 *   - Lowercase letters, numbers, dots (.), and hyphens (-) ONLY.
 *   - Must START and END with a letter or number (not a dot or hyphen).
 *   - No two consecutive dots; cannot be formatted as an IP address (e.g. 192.168.1.1).
 *   - Must NOT start with the prefix "xn--", "sthree-", or end with "-s3alias"/
 *     "--ol-s3" (these are reserved for special AWS features like Access Points).
 *   - Avoid dots if you plan to use the bucket with TLS/virtual-hosted-style access
 *     and custom SSL certs (dots break wildcard cert matching).
 *
 * -------------------------------------------------------------------------------------
 * BUCKET-LEVEL SETTINGS (configured once, apply to all objects unless overridden)
 * -------------------------------------------------------------------------------------
 *   - Versioning            -> keep multiple versions of an object under one key.
 *   - Default encryption    -> auto-encrypt every new object (SSE-S3/SSE-KMS).
 *   - Lifecycle rules        -> auto-transition/expire objects (e.g. to Glacier, or delete).
 *   - Bucket Policy          -> resource-based JSON policy controlling who can access it.
 *   - Block Public Access    -> account/bucket-level switches that override ACLs/policies
 *                               to forcibly prevent public exposure (ON by default - good!).
 *   - Static website hosting -> serve the bucket's objects as a public website.
 *   - CORS configuration     -> allow cross-origin browser requests (e.g. direct uploads
 *                               from a web app via presigned URLs).
 *   - Replication (CRR/SRR)  -> auto-copy objects to another bucket (cross/same region).
 *
 * -------------------------------------------------------------------------------------
 * QUICK Q&A (INTERVIEW)
 * -------------------------------------------------------------------------------------
 * Q1: Is an S3 bucket a filesystem with real folders?
 *     -> No. It's a flat namespace of key-value objects; "folders" are just a UI
 *        convention for keys containing "/" delimiters.
 * Q2: Why must bucket names be globally unique?
 *     -> Buckets are addressable via a global DNS-style endpoint
 *        (bucket-name.s3.amazonaws.com), so the name must be unique across all AWS
 *        customers, not just your account.
 * Q3: Can you move a bucket to another region after creation?
 *     -> No, the region is fixed at creation. To "move" data, create a new bucket in
 *        the target region and copy/replicate objects into it, then delete the old one.
 * Q4: Can a bucket be nested inside another bucket?
 *     -> No, buckets cannot be nested - they're a flat, non-hierarchical collection
 *        at the account level.
 * Q5: How many objects can a single bucket hold?
 *     -> Effectively unlimited - S3 scales storage and request throughput automatically.
 * Q6: What's the default per-account bucket limit?
 *     -> 100 buckets by default (soft limit), can be raised up to 1,000 on request.
 *
 * ONE-LINER SUMMARY:
 * A bucket is a globally-unique, region-bound, flat container for objects - not a
 * filesystem - and most of S3's cross-cutting behavior (versioning, encryption,
 * access policy) is configured at the bucket level.
 *
 * -------------------------------------------------------------------------------------
 * The main() below validates sample bucket names against the real AWS naming rules.
 * =====================================================================================
 */
public class Bucket {

    public static void main(String[] args) {
        String[] candidateNames = {
                "my-application-bucket",   // valid
                "My-App-Bucket",           // invalid: uppercase letters
                "ab",                      // invalid: too short (< 3 chars)
                "192.168.1.1",             // invalid: formatted as an IP address
                "-starts-with-hyphen",     // invalid: must start with letter/number
                "ends.with.dot.",          // invalid: must end with letter/number
                "has..double.dot"          // invalid: consecutive dots not allowed
        };

        // A real S3Client - building it does NOT contact AWS (credential/region
        // resolution is lazy, only performed when a request is actually executed),
        // so this is safe to run with no AWS account/credentials configured.
        try (S3Client s3 = S3Client.builder().region(Region.AP_SOUTH_1).build()) {
            for (String name : candidateNames) {
                if (isValidBucketName(name)) {
                    CreateBucketRequest request = CreateBucketRequest.builder()
                            .bucket(name)
                            .createBucketConfiguration(CreateBucketConfiguration.builder()
                                    .locationConstraint(BucketLocationConstraint.AP_SOUTH_1)
                                    .build())
                            .build();
                    System.out.printf("%-25s -> VALID   %s%n", name, request);
                } else {
                    System.out.printf("%-25s -> INVALID (fails AWS naming rules)%n", name);
                }
            }
            System.out.println("\nClient configured for region: " + s3.serviceClientConfiguration().region());
        }
    }

    /**
     * Simplified check of the real AWS S3 bucket naming rules, for teaching purposes.
     */
    private static boolean isValidBucketName(String name) {
        if (name.length() < 3 || name.length() > 63) return false;
        if (!name.matches("^[a-z0-9][a-z0-9.-]*[a-z0-9]$")) return false;   // charset + start/end
        if (name.contains("..")) return false;                             // no consecutive dots
        if (name.matches("^(\\d{1,3}\\.){3}\\d{1,3}$")) return false;       // not an IP address
        return true;
    }
}
