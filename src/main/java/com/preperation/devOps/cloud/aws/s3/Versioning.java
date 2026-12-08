package com.preperation.devOps.cloud.aws.s3;

import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.BucketVersioningStatus;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.ListObjectVersionsRequest;
import software.amazon.awssdk.services.s3.model.PutBucketVersioningRequest;
import software.amazon.awssdk.services.s3.model.VersioningConfiguration;

/*
 * =====================================================================================
 *                                S3 - VERSIONING
 * =====================================================================================
 *
 * WHAT IS IT?
 * -----------
 * VERSIONING keeps MULTIPLE VARIANTS of an object under the SAME key over time,
 * instead of every PUT/DELETE silently and permanently overwriting/removing the
 * previous data. Protects against accidental overwrites, accidental deletes, and
 * provides a built-in rollback mechanism.
 *
 * >>> NOTE ON THIS FILE <<<
 * This file covers the state machine (unversioned/enabled/suspended), what a
 * DELETE really does once enabled, and cost implications. The main() below
 * simulates a tiny versioned key-value store to make "delete marker" concrete.
 *
 * -------------------------------------------------------------------------------------
 * BUCKET VERSIONING STATES (it's a one-way-ish switch, not a simple on/off)
 * -------------------------------------------------------------------------------------
 *   1) UNVERSIONED (default for a new bucket) -> every PUT to an existing key
 *      overwrites it permanently; every DELETE permanently removes the object.
 *   2) ENABLED -> every PUT to a key creates a NEW VERSION (with a unique VersionId)
 *      and makes it the CURRENT version; old versions are retained, not deleted.
 *   3) SUSPENDED -> new PUTs stop creating new versions (they behave like
 *      unversioned PUTs going forward), BUT all versions created while versioning
 *      was previously ENABLED are preserved and still retrievable.
 *   -> IMPORTANT: once a bucket has been ENABLED, it can only move to SUSPENDED -
 *      it can NEVER go back to a true "never versioned" state again.
 *
 * -------------------------------------------------------------------------------------
 * WHAT DELETE ACTUALLY DOES ONCE VERSIONING IS ENABLED (the #1 asked detail)
 * -------------------------------------------------------------------------------------
 *   DeleteObject(key)          -> does NOT erase any data. It inserts a DELETE
 *                                MARKER as the new "current version" of that key.
 *                                The object now appears "gone" in a normal listing/
 *                                GET (404), but all prior versions are still intact
 *                                and retrievable by VersionId.
 *   DeleteObject(key, versionId) -> PERMANENTLY deletes that SPECIFIC version (this
 *                                IS truly irreversible, and this is also how you
 *                                remove a delete marker to "undelete" an object).
 *   -> To truly restore a "deleted" object: delete the delete-marker version (or
 *      just fetch the prior VersionId's content and re-PUT it as the new current).
 *
 * -------------------------------------------------------------------------------------
 * MFA DELETE (extra protection layer, often paired with versioning)
 * -------------------------------------------------------------------------------------
 *   An optional bucket setting requiring MFA (Multi-Factor Authentication) to:
 *     - permanently delete an object VERSION, or
 *     - change the bucket's versioning state itself.
 *   Can only be enabled/disabled by the bucket OWNER (root account) via CLI/API with
 *   a valid MFA code - not configurable from the console UI.
 *
 * -------------------------------------------------------------------------------------
 * COST IMPLICATIONS (frequently missed in design discussions)
 * -------------------------------------------------------------------------------------
 *   Every version is billed as a FULL, SEPARATE object in storage - versioning can
 *   silently multiply your storage bill if objects are overwritten often. Mitigate
 *   with a LIFECYCLE RULE that expires NON-CURRENT versions after N days (e.g. "keep
 *   the last 3 versions" or "delete non-current versions older than 90 days").
 *
 * -------------------------------------------------------------------------------------
 * QUICK Q&A (INTERVIEW)
 * -------------------------------------------------------------------------------------
 * Q1: What happens when you DELETE an object in a versioning-ENABLED bucket?
 *     -> It is NOT actually removed - S3 inserts a delete marker as the new current
 *        version. The object disappears from normal GET/listing (behaves as deleted)
 *        but all previous versions remain stored and retrievable.
 * Q2: How do you permanently delete an object once versioning is on?
 *     -> You must call DeleteObject specifying the exact VersionId of each version
 *        you want gone - a plain DeleteObject(key) only adds a delete marker.
 * Q3: Can you turn versioning OFF entirely once it's been enabled?
 *     -> No - you can only SUSPEND it. Suspended stops creating new versions on
 *        future PUTs, but every version already created remains preserved forever
 *        (or until explicitly deleted/lifecycled).
 * Q4: How do you "undelete" an object after a delete marker was added?
 *     -> Delete the delete-marker version itself (making the prior real version
 *        current again), or simply copy the desired old VersionId's content into a
 *        fresh PUT as the new current version.
 * Q5: Why can versioning unexpectedly increase your AWS bill?
 *     -> Because EVERY version is stored and billed as a complete, independent
 *        object - frequent overwrites accumulate storage cost fast unless you add
 *        lifecycle rules to expire old/non-current versions.
 * Q6: What does MFA Delete protect against, specifically?
 *     -> Accidental or malicious PERMANENT version deletion, and unauthorized
 *        changes to the bucket's versioning configuration itself - requires a valid
 *        MFA code from the bucket owner's root account for either action.
 *
 * ONE-LINER SUMMARY:
 * Versioning turns DELETE into a soft, reversible "marker" instead of a permanent
 * action, protects against accidental overwrites, but bills every version as full
 * storage - pair it with lifecycle rules to control cost.
 *
 * -------------------------------------------------------------------------------------
 * The main() below simulates a minimal versioned key-value store.
 * =====================================================================================
 */
public class Versioning {

    public static void main(String[] args) {
        String bucket = "my-app-bucket";
        String key = "reports/q1.pdf";

        // The real request that turns versioning ON for a bucket.
        PutBucketVersioningRequest enableVersioning = PutBucketVersioningRequest.builder()
                .bucket(bucket)
                .versioningConfiguration(VersioningConfiguration.builder()
                        .status(BucketVersioningStatus.ENABLED)
                        .build())
                .build();

        // A plain DeleteObjectRequest (no versionId) - once versioning is enabled, S3
        // turns this into inserting a DELETE MARKER rather than erasing anything.
        DeleteObjectRequest softDelete = DeleteObjectRequest.builder()
                .bucket(bucket)
                .key(key)
                .build();

        // To PERMANENTLY remove a specific version (or remove a delete marker to
        // "undelete"), you must target its exact versionId.
        DeleteObjectRequest permanentDeleteOfOneVersion = DeleteObjectRequest.builder()
                .bucket(bucket)
                .key(key)
                .versionId("3HL4kqtJlcpXroDTDmjVBH40Nrjfkd")   // a real versionId looks like this
                .build();

        ListObjectVersionsRequest listVersions = ListObjectVersionsRequest.builder()
                .bucket(bucket)
                .prefix(key)
                .build();

        try (S3Client s3 = S3Client.builder().region(Region.AP_SOUTH_1).build()) {
            System.out.println("PutBucketVersioningRequest (enable): " + enableVersioning);
            System.out.println("\nDeleteObjectRequest (soft delete -> inserts a delete marker):");
            System.out.println("  " + softDelete);
            System.out.println("\nDeleteObjectRequest (targets one versionId -> permanent):");
            System.out.println("  " + permanentDeleteOfOneVersion);
            System.out.println("\nListObjectVersionsRequest (see every version, incl. delete markers):");
            System.out.println("  " + listVersions);
            System.out.println("\n(DeleteObjectResponse real accessors: .deleteMarker() -> Boolean, .versionId() -> String)");
            System.out.println("(Client built for region " + s3.serviceClientConfiguration().region() + " - no network call made.)");
        }
    }
}
