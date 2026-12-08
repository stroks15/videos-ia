import { createHash } from "node:crypto";

/**
 * Build a stable queue identifier for the semantic content of a Motion3D job.
 * created_at is transport metadata and must not defeat idempotency on retries.
 */
export function makeMotion3DJobId(manifest) {
  if (!manifest || typeof manifest !== "object" || Array.isArray(manifest)) {
    throw new TypeError("Motion3D manifest must be an object.");
  }

  const { created_at: _createdAt, ...semanticManifest } = manifest;
  const canonical = JSON.stringify(semanticManifest);
  const fingerprint = createHash("sha256").update(canonical).digest("hex").slice(0, 32);
  return `m3d-${fingerprint}`;
}
