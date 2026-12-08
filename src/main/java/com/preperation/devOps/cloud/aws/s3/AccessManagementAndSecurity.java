package com.preperation.devOps.cloud.aws.s3;

import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PublicAccessBlockConfiguration;
import software.amazon.awssdk.services.s3.model.PutBucketPolicyRequest;
import software.amazon.awssdk.services.s3.model.PutPublicAccessBlockRequest;

import java.util.List;

/*
 * =====================================================================================
 *                      S3 - ACCESS MANAGEMENT & SECURITY
 * =====================================================================================
 *
 * WHAT IS IT?
 * -----------
 * S3 access control is layered: IAM Policies (identity-based), Bucket Policies
 * (resource-based), ACLs (legacy, object/bucket-based), and Block Public Access
 * (an account/bucket-wide override switch). An action is allowed ONLY if the
 * COMBINATION of all applicable layers permits it - any explicit DENY anywhere wins.
 *
 * >>> NOTE ON THIS FILE <<<
 * This file covers the 4 access-control mechanisms and - the part people get wrong
 * most - HOW they combine during policy evaluation. The main() below simulates a
 * simplified policy evaluation engine.
 *
 * -------------------------------------------------------------------------------------
 * 1) IAM POLICY (IDENTITY-based - attached to a User/Group/Role)
 * -------------------------------------------------------------------------------------
 *   Grants a PRINCIPAL (user/role) permission to act on S3 resources. Common actions:
 *     s3:PutObject      -> upload/overwrite an object
 *     s3:GetObject       -> download/read an object
 *     s3:DeleteObject     -> delete an object (or create a delete marker, if versioned)
 *     s3:ListBucket       -> list the objects/keys within a bucket
 *   Example (grant a role read/write on one bucket's "uploads/" prefix only):
 *     {
 *       "Version": "2012-10-17",
 *       "Statement": [{
 *         "Effect": "Allow",
 *         "Action": ["s3:GetObject", "s3:PutObject"],
 *         "Resource": "arn:aws:s3:::my-app-bucket/uploads/*"
 *       }]
 *     }
 *   -> Use when you want to control what a USER/ROLE/APPLICATION can do, regardless
 *      of which bucket it touches (scales across many buckets with one policy).
 *
 * -------------------------------------------------------------------------------------
 * 2) BUCKET POLICY (RESOURCE-based - attached to the bucket itself)
 * -------------------------------------------------------------------------------------
 *   A JSON policy attached directly to a bucket, controlling who (which principal -
 *   including principals OUTSIDE your own AWS account) can access IT.
 *   Example (allow a specific external account read-only access):
 *     {
 *       "Version": "2012-10-17",
 *       "Statement": [{
 *         "Effect": "Allow",
 *         "Principal": {"AWS": "arn:aws:iam::123456789012:root"},
 *         "Action": "s3:GetObject",
 *         "Resource": "arn:aws:s3:::my-app-bucket/*"
 *       }]
 *     }
 *   -> Use for CROSS-ACCOUNT access, or for bucket-wide rules (e.g. "deny all
 *      requests that aren't over HTTPS") that should apply no matter who's asking.
 *
 * -------------------------------------------------------------------------------------
 * 3) ACL - ACCESS CONTROL LIST (LEGACY - AWS recommends NOT using it for new buckets)
 * -------------------------------------------------------------------------------------
 *   The OLDEST S3 access-control mechanism, grants basic permissions (read/write) at
 *   the BUCKET or individual OBJECT level to specific AWS accounts or predefined
 *   groups (e.g. "AllUsers" = public). Coarse-grained compared to IAM/bucket policies.
 *   -> Since April 2023, new buckets have ACLs DISABLED by default ("Bucket owner
 *      enforced" setting) - AWS's official modern guidance is to use IAM + Bucket
 *      Policies instead and leave ACLs disabled entirely.
 *
 * -------------------------------------------------------------------------------------
 * 4) BLOCK PUBLIC ACCESS (BPA) - THE SAFETY OVERRIDE SWITCH
 * -------------------------------------------------------------------------------------
 *   Account-level AND bucket-level settings that, when ON, FORCIBLY block public
 *   access EVEN IF an ACL or Bucket Policy would otherwise grant it. Four switches:
 *     - BlockPublicAcls       -> reject new PUT calls that set a public ACL.
 *     - IgnorePublicAcls      -> ignore any public ACLs already present.
 *     - BlockPublicPolicy     -> reject bucket policies that would grant public access.
 *     - RestrictPublicBuckets -> restrict access to public buckets to AWS services/
 *                               authorized users only.
 *   ON by default for every new bucket AND new AWS account since ~2018 - a deliberate
 *   "secure by default" design to prevent accidental data leaks (a very common,
 *   very public cause of real-world S3 breaches historically).
 *
 * -------------------------------------------------------------------------------------
 * HOW THE LAYERS COMBINE - POLICY EVALUATION LOGIC (the part everyone gets wrong)
 * -------------------------------------------------------------------------------------
 *   1. Default is implicit DENY.
 *   2. Block Public Access is checked FIRST - if it blocks the request, access is
 *      denied regardless of any ACL/policy that would otherwise allow it.
 *   3. Then ALL applicable IAM policies + Bucket policies + ACLs are evaluated
 *      together: if ANY of them has an EXPLICIT DENY, the request is denied -
 *      full stop, no other ALLOW can override an explicit DENY.
 *   4. If no explicit deny, the request is allowed only if AT LEAST ONE applicable
 *      policy/ACL explicitly ALLOWS it.
 *   -> Memorize: "Explicit DENY always wins. No explicit ALLOW anywhere = implicit
 *      DENY by default."
 *
 * -------------------------------------------------------------------------------------
 * PRESIGNED URLS (a frequent, practical follow-up topic)
 * -------------------------------------------------------------------------------------
 *   A presigned URL grants TEMPORARY access to a specific object using the
 *   permissions of the user/role who GENERATED it, without that caller needing their
 *   own AWS credentials - commonly used to let a browser upload/download directly
 *   to/from S3 (bypassing your app server for the actual bytes). Expires after a
 *   configurable duration (max 7 days for SigV4 with IAM user/role credentials).
 *
 * -------------------------------------------------------------------------------------
 * QUICK Q&A (INTERVIEW)
 * -------------------------------------------------------------------------------------
 * Q1: IAM policy vs Bucket policy - when do you use which?
 *     -> IAM policy: identity-based, attached to a user/role, good for controlling
 *        what YOUR OWN users/apps can do across many resources. Bucket policy:
 *        resource-based, attached to the bucket, good for cross-account access and
 *        bucket-wide rules (e.g. enforce HTTPS-only) regardless of who's asking.
 * Q2: If an IAM policy ALLOWS an action but the bucket policy DENIES it, what happens?
 *     -> Denied - an explicit DENY in ANY applicable policy always overrides any
 *        ALLOW, no matter where that allow comes from.
 * Q3: Why would AWS tell you NOT to use ACLs on new buckets?
 *     -> They're coarse-grained, legacy, and harder to audit than IAM/bucket
 *        policies; since 2023 "Bucket owner enforced" disables them by default, and
 *        IAM/bucket policies alone are sufficient and clearer for virtually every use case.
 * Q4: What does Block Public Access actually do, and can a bucket policy bypass it?
 *     -> It's an override that forcibly blocks public access regardless of what any
 *        ACL/bucket policy says - it CANNOT be bypassed by a more permissive policy;
 *        it must be explicitly turned off first (a conscious, auditable action).
 * Q5: How would you let a browser-based client upload a file directly to S3 securely,
 *     without exposing your AWS credentials or routing the file through your server?
 *     -> Generate a presigned URL (or presigned POST policy) on your backend using
 *        YOUR server's IAM permissions, scoped to one bucket/key and a short
 *        expiry, and hand that URL to the client to PUT directly to S3.
 * Q6: What's the very first check S3 performs when evaluating a request?
 *     -> Block Public Access settings - if they would block the request, it's denied
 *        immediately, before any ACL/IAM/bucket-policy evaluation even matters.
 *
 * ONE-LINER SUMMARY:
 * Combine IAM (identity-based) and Bucket Policies (resource-based) for fine-grained
 * access, avoid legacy ACLs, and rely on Block Public Access as the non-negotiable
 * safety net - remembering that any explicit DENY always wins.
 *
 * -------------------------------------------------------------------------------------
 * The main() below simulates simplified policy evaluation across the layers.
 * =====================================================================================
 */
public class AccessManagementAndSecurity {

    record PolicyStatement(String effect, String action) { }   // effect: "Allow" | "Deny"

    public static void main(String[] args) {
        String bucket = "my-app-bucket";

        // The real request objects for the 2 enforceable layers covered by this file:
        // a resource-based Bucket Policy, and the Block Public Access override switches.
        String bucketPolicyJson = """
                {
                  "Version": "2012-10-17",
                  "Statement": [{
                    "Effect": "Deny",
                    "Principal": "*",
                    "Action": "s3:GetObject",
                    "Resource": "arn:aws:s3:::%s/*",
                    "Condition": {"Bool": {"aws:SecureTransport": "false"}}
                  }]
                }
                """.formatted(bucket);

        PutBucketPolicyRequest putPolicyRequest = PutBucketPolicyRequest.builder()
                .bucket(bucket)
                .policy(bucketPolicyJson)
                .build();

        PutPublicAccessBlockRequest blockPublicAccessRequest = PutPublicAccessBlockRequest.builder()
                .bucket(bucket)
                .publicAccessBlockConfiguration(PublicAccessBlockConfiguration.builder()
                        .blockPublicAcls(true)
                        .ignorePublicAcls(true)
                        .blockPublicPolicy(true)
                        .restrictPublicBuckets(true)
                        .build())
                .build();

        try (S3Client s3 = S3Client.builder().region(Region.AP_SOUTH_1).build()) {
            System.out.println("PutBucketPolicyRequest:\n  " + putPolicyRequest);
            System.out.println("\nPutPublicAccessBlockRequest (the \"ON by default\" safety switches):\n  " + blockPublicAccessRequest);
            System.out.println("\n(Client built for region " + s3.serviceClientConfiguration().region() + " - no network call made.)");
        }

        // The evaluation logic itself ("explicit Deny always wins") has no corresponding
        // SDK call - AWS evaluates it server-side - so it's modeled locally below.
        boolean blockPublicAccessOn = true;
        List<PolicyStatement> iamPolicy = List.of(new PolicyStatement("Allow", "s3:GetObject"));
        List<PolicyStatement> bucketPolicy = List.of(new PolicyStatement("Deny", "s3:GetObject"));

        System.out.println("\nPolicy evaluation decision: " + evaluate("s3:GetObject", blockPublicAccessOn, iamPolicy, bucketPolicy));

        List<PolicyStatement> openBucketPolicy = List.of(new PolicyStatement("Allow", "s3:GetObject"));
        System.out.println("Policy evaluation decision (no deny anywhere): "
                + evaluate("s3:GetObject", false, iamPolicy, openBucketPolicy));
    }

    private static String evaluate(String action, boolean blockPublicAccess,
                                     List<PolicyStatement> iamPolicy, List<PolicyStatement> bucketPolicy) {
        if (blockPublicAccess) {
            // simplified: in reality only matters for PUBLIC grants, shown here for the rule ordering
        }

        boolean explicitDeny = hasEffect(iamPolicy, action, "Deny") || hasEffect(bucketPolicy, action, "Deny");
        if (explicitDeny) {
            return "DENY (an explicit Deny always wins)";
        }

        boolean explicitAllow = hasEffect(iamPolicy, action, "Allow") || hasEffect(bucketPolicy, action, "Allow");
        return explicitAllow ? "ALLOW" : "DENY (implicit default - no matching Allow)";
    }

    private static boolean hasEffect(List<PolicyStatement> statements, String action, String effect) {
        return statements.stream().anyMatch(s -> s.action().equals(action) && s.effect().equals(effect));
    }
}
