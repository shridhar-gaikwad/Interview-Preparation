package com.preperation.devOps.cloud.aws.s3;

import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.StorageClass;

/*
 * =====================================================================================
 *                              S3 - STORAGE CLASSES
 * =====================================================================================
 *
 * WHAT IS IT?
 * -----------
 * A STORAGE CLASS determines HOW an object is stored, its DURABILITY/AVAILABILITY,
 * RETRIEVAL behavior/cost, and most importantly its PRICE PER GB. You choose a class
 * per object (or let a Lifecycle Rule auto-transition it over time) based on how
 * often and how fast you need to access it. Billing is pay-as-you-use and varies
 * significantly by class.
 *
 * >>> NOTE ON THIS FILE <<<
 * This is the single most-asked S3 topic in interviews. The main() below implements
 * a tiny "recommend a storage class" rule engine based on access-frequency input.
 *
 * -------------------------------------------------------------------------------------
 * STORAGE CLASS COMPARISON TABLE
 * -------------------------------------------------------------------------------------
 *   Class                      | Use case                    | Availability | Retrieval
 *   --------------------------- | ---------------------------- | ------------ | ---------
 *   S3 Standard                 | Frequently accessed, hot data| 99.99%       | Milliseconds
 *   S3 Intelligent-Tiering      | Unknown/changing access       | 99.9%        | Milliseconds
 *                               | patterns - auto moves objects |              | (auto-tiered)
 *                               | between tiers based on usage  |              |
 *   S3 Standard-IA              | Infrequent access, but need   | 99.9%        | Milliseconds
 *                               | millisecond access when hit   |              | (+ per-GB
 *                               | (backups, DR)                 |              |  retrieval fee)
 *   S3 One Zone-IA              | Infrequent access, data you   | 99.5%        | Milliseconds
 *                               | can afford to lose (single AZ,|              | (+ retrieval fee)
 *                               | ~20% cheaper than Standard-IA)|              |
 *   S3 Glacier Instant Retrieval| Archive data needed instantly | 99.9%        | Milliseconds
 *                               | but rarely (quarterly access) |              |
 *   S3 Glacier Flexible         | Archival, retrieval in        | 99.99%       | Minutes to
 *   Retrieval                   | minutes-to-hours is fine      |              | hours
 *   S3 Glacier Deep Archive     | Long-term archival, cheapest  | 99.99%       | ~12 hours
 *                               | storage, rarely ever accessed |              |
 *   S3 Reduced Redundancy (RRA) | LEGACY - deprecated, do not   | lower        | Milliseconds
 *                               | use for new workloads         | durability   |
 *
 *   DURABILITY: ALL current classes (except legacy RRS) offer the same famous
 *   "11 nines" (99.999999999%) durability - durability is about not LOSING data;
 *   availability is about whether you can ACCESS it right now. One Zone-IA is the
 *   exception on AVAILABILITY (single AZ = AZ failure can make data unavailable,
 *   though still durable elsewhere... actually not replicated cross-AZ at all, so
 *   it's genuinely at higher risk - that's exactly why it's cheaper).
 *
 * -------------------------------------------------------------------------------------
 * MINIMUM STORAGE DURATION & EARLY DELETE FEES (commonly tested gotcha)
 * -------------------------------------------------------------------------------------
 *   - Standard-IA / One Zone-IA : 30-day minimum storage charge.
 *   - Glacier Flexible Retrieval : 90-day minimum.
 *   - Glacier Deep Archive       : 180-day minimum.
 *   Deleting/transitioning an object BEFORE the minimum duration still bills you for
 *   the full minimum period - a major cost trap for short-lived data.
 *
 * -------------------------------------------------------------------------------------
 * LIFECYCLE RULES (automating class transitions)
 * -------------------------------------------------------------------------------------
 *   A Lifecycle Rule auto-transitions or expires objects based on AGE, e.g.:
 *       Day 0   -> S3 Standard (hot)
 *       Day 30  -> transition to S3 Standard-IA
 *       Day 90  -> transition to S3 Glacier Flexible Retrieval
 *       Day 365 -> expire (delete permanently)
 *   Can also target specific prefixes/tags, and clean up incomplete multipart
 *   uploads automatically (a real cost-saver many teams forget to configure).
 *
 * -------------------------------------------------------------------------------------
 * QUICK Q&A (INTERVIEW)
 * -------------------------------------------------------------------------------------
 * Q1: Which storage class would you use for data accessed unpredictably?
 *     -> S3 Intelligent-Tiering - it automatically moves objects between access tiers
 *        based on observed usage, with no retrieval fee and no performance hit.
 * Q2: Standard-IA vs One Zone-IA - what's the real trade-off?
 *     -> Same millisecond access and per-GB storage savings over Standard, but
 *        One Zone-IA stores data in only ONE Availability Zone (no cross-AZ
 *        replication), so it's ~20% cheaper but at real risk of unavailability/
        loss if that single AZ has an issue - use only for easily-recreatable data.
 * Q3: What's the difference between durability and availability?
 *     -> Durability = probability the data is NOT lost over time (S3 guarantees
 *        11 nines across most classes). Availability = probability you can
 *        successfully access the data RIGHT NOW (varies more by class, e.g. One
 *        Zone-IA has lower availability due to single-AZ storage).
 * Q4: How would you reduce storage cost for logs accessed daily for a month, then
 *     rarely, then almost never after a year?
 *     -> A Lifecycle Rule: Standard for 30 days -> Standard-IA/Glacier Instant
 *        Retrieval for a few months -> Glacier Deep Archive after a year -> expire
 *        after the retention period ends.
 * Q5: What is the minimum storage duration gotcha, and why does it matter?
 *     -> IA and Glacier classes bill a MINIMUM number of days regardless of actual
 *        deletion time (30/90/180 days respectively) - deleting early still incurs
 *        the full minimum charge, so these classes are wrong for short-lived data.
 * Q6: S3 Standard vs Glacier Deep Archive - what's the core trade-off?
 *     -> Cost vs retrieval speed: Standard is the most expensive per GB but gives
 *        millisecond access; Deep Archive is the cheapest storage available but
 *        retrieval can take up to ~12 hours - purely for "almost never touched"
 *        long-term archives (compliance, backups).
 *
 * ONE-LINER SUMMARY:
 * Pick a storage class by matching ACCESS FREQUENCY and RETRIEVAL-SPEED NEEDS against
 * cost - and automate the whole decision over an object's lifetime with Lifecycle Rules.
 *
 * -------------------------------------------------------------------------------------
 * The main() below is a tiny rule engine that recommends a class from access pattern.
 * =====================================================================================
 */
public class StorageClasses {

    public enum AccessFrequency { FREQUENT, UNPREDICTABLE, INFREQUENT_BUT_CRITICAL, RARE_RECREATABLE, ARCHIVE_INSTANT, ARCHIVE_SLOW_OK }

    public static void main(String[] args) {
        try (S3Client s3 = S3Client.builder().region(Region.AP_SOUTH_1).build()) {
            for (AccessFrequency pattern : AccessFrequency.values()) {
                StorageClass recommended = recommend(pattern);
                // The REAL way a storage class is selected - set directly on the PutObjectRequest
                // builder using the actual software.amazon.awssdk.services.s3.model.StorageClass enum.
                PutObjectRequest request = PutObjectRequest.builder()
                        .bucket("my-app-bucket")
                        .key("data/" + pattern.name().toLowerCase() + ".dat")
                        .storageClass(recommended)
                        .build();
                System.out.printf("%-26s -> %-22s %s%n", pattern, recommended, request);
            }
            System.out.println("\n(Client built for region " + s3.serviceClientConfiguration().region() + " - no network call made.)");
        }
    }

    private static StorageClass recommend(AccessFrequency pattern) {
        return switch (pattern) {
            case FREQUENT -> StorageClass.STANDARD;
            case UNPREDICTABLE -> StorageClass.INTELLIGENT_TIERING;
            case INFREQUENT_BUT_CRITICAL -> StorageClass.STANDARD_IA;
            case RARE_RECREATABLE -> StorageClass.ONEZONE_IA;
            case ARCHIVE_INSTANT -> StorageClass.GLACIER_IR;
            case ARCHIVE_SLOW_OK -> StorageClass.DEEP_ARCHIVE;
        };
    }
}
