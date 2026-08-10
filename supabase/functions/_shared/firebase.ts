import { createRemoteJWKSet, jwtVerify } from "npm:jose@5.9.6";

const projectId = Deno.env.get("FIREBASE_PROJECT_ID") || "auria-7720c";
const firebaseKeys = createRemoteJWKSet(
  new URL("https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com"),
  { timeoutDuration: 5_000 },
);

export type FirebaseIdentity = {
  uid: string;
  name: string;
  email: string;
  picture: string | null;
};

export async function firebaseIdentity(req: Request): Promise<FirebaseIdentity> {
  const token = req.headers.get("Authorization")?.replace(/^Bearer\s+/i, "").trim();
  if (!token) throw new Error("missing_token");
  try {
    const { payload } = await jwtVerify(token, firebaseKeys, {
      issuer: `https://securetoken.google.com/${projectId}`,
      audience: projectId,
    });
    if (!payload.sub || payload.sub.length > 128) throw new Error("invalid_sub");
    const email = String(payload.email || "").trim().toLowerCase();
    return {
      uid: payload.sub,
      name: String(payload.name || email.split("@")[0] || "Usuário").trim().slice(0, 80),
      email,
      picture: payload.picture ? String(payload.picture).slice(0, 1_000) : null,
    };
  } catch {
    throw new Error("invalid_token");
  }
}
