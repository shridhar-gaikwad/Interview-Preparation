package com.preperation.devOps.cloud.aws.s3;

import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;

/*
 * =====================================================================================
 *                                  S3 - OBJECT KEY
 * =====================================================================================
 *
 * WHAT IS IT?
 * -----------
 * The KEY is the UNIQUE identifier of an object WITHIN its bucket. There is no
 * separate "path" and "filename" in S3 - the entire string (including any "/"
 * characters) IS the key.
 *
 * >>> NOTE ON THIS FILE <<<
 * Keys look trivial but are a favourite deep-dive topic - uniqueness rules, how
 * "folders" are really just key prefixes, and the old (now largely obsolete)
 * performance advice about sequential key prefixes. The main() below builds keys
 * from parts and demonstrates prefix-based "folder" listing.
 *
 * -------------------------------------------------------------------------------------
 * KEY UNIQUENESS RULE (the most commonly asked fact)
 * -------------------------------------------------------------------------------------
 *   Two objects in the SAME bucket CANNOT have the same key at the same time as
 *   separate CURRENT objects - a key identifies exactly one current object.
 *
 *   HOWEVER: with VERSIONING ENABLED, multiple VERSIONS can exist under the SAME
 *   key simultaneously (each with its own unique VersionId) - uploading again to an
 *   existing key doesn't overwrite/delete the old data, it just adds a new version
 *   and makes it the current one. (See Versioning.java.)
 *
 * -------------------------------------------------------------------------------------
 * KEYS vs "FOLDERS" (ties back to Bucket.java's flat-namespace model)
 * -------------------------------------------------------------------------------------
 *   Key: "documents/invoices/2024/invoice-101.pdf"
 *   - This is ONE key, a single flat string.
 *   - The "/" characters are just a convention (a DELIMITER) that the Console/CLI/
 *     SDK use to visually group and list keys as if they were folders.
 *   - "documents/", "documents/invoices/", etc. are called PREFIXES - you can list
 *     all keys sharing a prefix (used heavily for logical organization and for
 *     scoping IAM/bucket policies to a "folder").
 *
 * -------------------------------------------------------------------------------------
 * KEY NAMING LIMITS & SAFE CHARACTERS
 * -------------------------------------------------------------------------------------
 *   - Max length: 1,024 bytes (UTF-8 encoded).
 *   - Safe characters (no special encoding headaches): letters, numbers,
 *     / ! - _ . * ' ( )
 *   - Characters needing extra care / URL-encoding: spaces, & $ @ = ; : + , ? \ { } ^ % ` " > < ~ # |
 *   - Avoid leading "/" (creates a key with an empty first path segment - confusing,
 *     not actually invalid).
 *
 * -------------------------------------------------------------------------------------
 * KEY NAMING FOR PERFORMANCE - OLD ADVICE vs CURRENT REALITY (classic interview trap)
 * -------------------------------------------------------------------------------------
 *   OLD (pre-2018) ADVICE: avoid sequential key prefixes (e.g. timestamps, incrementing
 *   IDs like "2024-01-01-file1", "2024-01-02-file2") because S3 partitioned keys by
 *   prefix, and a sequential pattern could create a "hot partition", throttling
 *   requests. The common workaround was adding a random HASH PREFIX
 *   (e.g. "a3f9-2024-01-01-file1") to spread load across partitions.
 *
 *   CURRENT REALITY (since mid-2018): S3 automatically scales request rate per
 *   prefix and no longer has these partition hot-spot limits for sequential key
 *   names - each prefix now supports thousands of requests/sec by default. The old
 *   "randomize your key prefix" trick is NO LONGER NECESSARY for performance.
 *   -> Interview tip: mention you KNOW the historical reason, but that it's
 *      obsolete advice today - this signals depth without giving outdated guidance.
 *
 * -------------------------------------------------------------------------------------
 * QUICK Q&A (INTERVIEW)
 * -------------------------------------------------------------------------------------
 * Q1: Can two objects share the same key in the same bucket?
 *     -> Not as two separate CURRENT objects. Without versioning, a second upload to
 *        the same key simply overwrites the first. WITH versioning enabled, the old
 *        object isn't deleted - it becomes a non-current version under that key.
 * Q2: Does S3 have real folders/directories?
 *     -> No - "folders" are a UI illusion built from keys that share a common "/"-
 *        delimited prefix. (See Bucket.java.)
 * Q3: What's the maximum length of an object key?
 *     -> 1,024 bytes, UTF-8 encoded.
 * Q4: Why did people used to add random prefixes to S3 keys, and is it still needed?
 *     -> To avoid request throttling from "hot" sequential key partitions. S3's
 *        internal partitioning has scaled past this limitation since 2018, so it's
 *        no longer necessary for performance (though some teams still do it for
 *        other reasons, like even distribution across S3 Inventory reports).
 * Q5: If you upload a new object to an existing key (no versioning), what happens to
 *     the old object?
 *     -> It is permanently replaced/overwritten - unrecoverable without versioning.
 *
 * ONE-LINER SUMMARY:
 * The key is the single, unique (per current-object) string identifier of an object
 * in its bucket - "/" in a key is just a display convention, not a real folder
 * boundary, and the old advice to randomize key prefixes for performance is obsolete.
 *
 * -------------------------------------------------------------------------------------
 * The main() below builds keys from parts and simulates prefix-based "folder" listing.
 * =====================================================================================
 */
public class ObjectKey {

    public static void main(String[] args) {
        String bucket = "employee-documents";

        // There's no special "path" API in S3 - application code just joins segments
        // with "/" to form the flat key string before handing it to the SDK.
        String builtKey = String.join("/", "employees", "101", "profile.jpg");
        System.out.println("Built key: " + builtKey);

        GetObjectRequest getRequest = GetObjectRequest.builder()
                .bucket(bucket)
                .key(builtKey)
                .build();
        System.out.println("GetObjectRequest: " + getRequest);

        // "Listing a folder" is really just a prefix + delimiter query over the flat
        // key namespace - this IS the actual request the Console sends to render folders.
        ListObjectsV2Request listRequest = ListObjectsV2Request.builder()
                .bucket(bucket)
                .prefix("documents/")
                .delimiter("/")
                .build();

        try (S3Client s3 = S3Client.builder().region(Region.AP_SOUTH_1).build()) {
            System.out.println("\nListObjectsV2Request (simulates browsing \"documents/\" as a folder):");
            System.out.println("  " + listRequest);
            System.out.println("\n(Client built for region " + s3.serviceClientConfiguration().region()
                    + " - no network call made; listObjectsV2(listRequest) is what the Console runs under the hood.)");
        }
    }
}
