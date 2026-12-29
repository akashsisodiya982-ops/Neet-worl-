/**
 * Prof. NEET — Free-Only Multi-AI Smart Router & Admin Control Module
 *
 * Zero-dependency ES module imported by payment-backend/worker.js.
 *
 * Core Safety Guarantees:
 * - ZERO paid API auto-use: OpenRouter hard-blocks any model that does NOT end with ":free"
 *   (or equal "openrouter/free"). Paid APIs (OpenAI, Anthropic, etc.) are catalog-only.
 * - API keys live ONLY in Cloudflare Worker secrets (GROQ_API_KEY, OPENROUTER_API_KEY).
 * - Never retries infinitely: max 1 attempt per eligible free provider/model in chain.
 * - Auto-cooldown on 429 / daily quota exhaustion until reset window passes.
 * - Response caching (KV) + per-user daily/monthly quota tracking + prompt safety filter.
 * - If all server-side free models are unavailable/exhausted, logs an immediate Admin Alert
 *   and instructs the app to fall back to Firebase AI Logic (Gemini free tier) or show
 *   a clear cost-transparent notice to users.
 */

const AI_CONFIG_KEY = "ai:config";
const AI_STATS_KEY = "ai:stats";
const AI_COOLDOWN_KEY = "ai:cooldowns";
const APP_CONFIG_KEY = "app:config";
const AI_CACHE_PREFIX = "ai:cache:";
const AI_USER_QUOTA_PREFIX = "ai:quota:";

const CACHE_TTL_SECONDS = 24 * 60 * 60; // 24 hours
const QUOTA_TTL_SECONDS = 40 * 24 * 60 * 60; // ~40 days for monthly record
const MAX_AI_BODY_BYTES = 180_000; // supports small compressed images if needed
const MAX_PROMPT_CHARS = 8_000;
const REQUEST_TIMEOUT_MS = 18_000;
const DEFAULT_USER_DAILY_LIMIT = 40;
const DEFAULT_USER_MONTHLY_LIMIT = 800;

const GROQ_ENDPOINT = "https://api.groq.com/openai/v1/chat/completions";
const OPENROUTER_ENDPOINT = "https://openrouter.ai/api/v1/chat/completions";
const MISTRAL_ENDPOINT = "https://api.mistral.ai/v1/chat/completions";
const CEREBRAS_ENDPOINT = "https://api.cerebras.ai/v1/chat/completions";
const GITHUB_MODELS_ENDPOINT = "https://models.inference.ai.azure.com/chat/completions";
const NVIDIA_ENDPOINT = "https://integrate.api.nvidia.com/v1/chat/completions";
const GEMINI_OAI_ENDPOINT = "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions";
const COHERE_ENDPOINT = "https://api.cohere.com/compatibility/v1/chat/completions";

const VALID_TASKS = new Set([
  "FAST",
  "PHYSICS_NUMERICAL",
  "CHEMISTRY_REACTION",
  "BIOLOGY_NCERT",
  "VISION",
  "VIRTUAL_LAB",
  "GENERAL",
]);

export const GROQ_FREE_MODELS = [
  "openai/gpt-oss-120b",
  "openai/gpt-oss-20b",
  "qwen/qwen3-32b",
  "llama-3.3-70b-versatile",
  "meta-llama/llama-4-scout-17b-16e-instruct",
];

export const OPENROUTER_FREE_MODELS = [
  "openrouter/free",
  "nvidia/nemotron-3-ultra-550b-a55b:free",
  "nvidia/nemotron-3.5-super-vl:free",
  "nvidia/nemotron-3.5-lightning:free",
  "deepseek/deepseek-r1:free",
  "meta-llama/llama-3.3-70b-instruct:free",
  "google/gemma-3-27b-it:free",
  "qwen/qwen-2.5-72b-instruct:free",
];

export const DEFAULT_APK_DOWNLOAD_URL =
  "https://github.com/akashsisodiya982-ops/Neet-worl-/releases/latest/download/Prof-NEET.apk";

export function defaultAppConfig() {
  return {
    latestVersionCode: 7,
    latestVersionName: "1.6",
    updateTitle: "Prof. NEET v1.6 Update Available",
    updateMessage: "Required Phone & City verification, always-on update notifications, and Admin panel accuracy fixes. Tap Download APK to update safely.",
    apkDownloadUrl: DEFAULT_APK_DOWNLOAD_URL,
    forceUpdate: true,
    aiVirtualLabDailyFreeLimit: 5,
    features: {
      aiVirtualLab: true,
      geminiDirect: true,
      aiMentor: true,
      doubtSolver: true,
      pdfAiReader: true,
      drillGenerator: true,
      updateBanner: true,
    },
    updatedAtMs: 0,
  };
}

export const MODEL_QUOTA_SPECS = {
  "groq:openai/gpt-oss-120b": {
    provider: "groq",
    model: "openai/gpt-oss-120b",
    displayName: "Groq GPT-OSS 120B (Reasoning)",
    capability: "Hard Physics & Multi-step",
    dailyFreeLimit: 100,
    rpmLimit: 10,
    tpmLimit: 8000,
    resetHint: "Resets daily (UTC 00:00)",
    whenPaidStarts: "After 100 req/day or 10 req/min (upgrade to Groq Dev Tier)",
  },
  "groq:openai/gpt-oss-20b": {
    provider: "groq",
    model: "openai/gpt-oss-20b",
    displayName: "Groq GPT-OSS 20B (Fast)",
    capability: "Quick Doubts & Summaries",
    dailyFreeLimit: 100,
    rpmLimit: 10,
    tpmLimit: 8000,
    resetHint: "Resets daily (UTC 00:00)",
    whenPaidStarts: "After 100 req/day or 10 req/min (upgrade to Groq Dev Tier)",
  },
  "groq:qwen/qwen3-32b": {
    provider: "groq",
    model: "qwen/qwen3-32b",
    displayName: "Groq Qwen3 32B (NCERT/Chem)",
    capability: "Chemistry & Biology NCERT",
    dailyFreeLimit: 100,
    rpmLimit: 10,
    tpmLimit: 8000,
    resetHint: "Resets daily (UTC 00:00)",
    whenPaidStarts: "After 100 req/day or 10 req/min (upgrade to Groq Dev Tier)",
  },
  "openrouter:openrouter/free": {
    provider: "openrouter",
    model: "openrouter/free",
    displayName: "OpenRouter Auto Free Router",
    capability: "Auto-selects live :free model",
    dailyFreeLimit: 50,
    rpmLimit: 20,
    tpmLimit: 0,
    resetHint: "Resets daily (UTC 00:00)",
    whenPaidStarts: "After 50 RPD free ($10 one-time credit unlocks 1,000 RPD)",
  },
  "openrouter:nvidia/nemotron-3-ultra-550b-a55b:free": {
    provider: "openrouter",
    model: "nvidia/nemotron-3-ultra-550b-a55b:free",
    displayName: "Nemotron 3 Ultra 550B (:free)",
    capability: "Deep NCERT & Reasoning",
    dailyFreeLimit: 50,
    rpmLimit: 20,
    tpmLimit: 0,
    resetHint: "Resets daily (UTC 00:00)",
    whenPaidStarts: "After 50 RPD free ($10 credit unlocks 1,000 RPD)",
  },
  "openrouter:nvidia/nemotron-3.5-super-vl:free": {
    provider: "openrouter",
    model: "nvidia/nemotron-3.5-super-vl:free",
    displayName: "Nemotron 3.5 Super VL (:free)",
    capability: "Photo / Vision Doubts",
    dailyFreeLimit: 50,
    rpmLimit: 20,
    tpmLimit: 0,
    resetHint: "Resets daily (UTC 00:00)",
    whenPaidStarts: "After 50 RPD free ($10 credit unlocks 1,000 RPD)",
  },
  "openrouter:nvidia/nemotron-3.5-lightning:free": {
    provider: "openrouter",
    model: "nvidia/nemotron-3.5-lightning:free",
    displayName: "Nemotron 3.5 Lightning (:free)",
    capability: "Ultra-fast Text Backup",
    dailyFreeLimit: 50,
    rpmLimit: 20,
    tpmLimit: 0,
    resetHint: "Resets daily (UTC 00:00)",
    whenPaidStarts: "After 50 RPD free ($10 credit unlocks 1,000 RPD)",
  },
  "groq:llama-3.3-70b-versatile": {
    provider: "groq",
    model: "llama-3.3-70b-versatile",
    displayName: "Groq Llama 3.3 70B Versatile",
    capability: "Tutoring, Chemistry & Bio",
    dailyFreeLimit: 1000,
    rpmLimit: 30,
    tpmLimit: 12000,
    resetHint: "Resets daily (UTC 00:00)",
    whenPaidStarts: "After 1,000 RPD / 12K TPM (Groq Dev Tier)",
  },
  "groq:meta-llama/llama-4-scout-17b-16e-instruct": {
    provider: "groq",
    model: "meta-llama/llama-4-scout-17b-16e-instruct",
    displayName: "Groq Llama 4 Scout (Vision)",
    capability: "Fast Photo & Diagram Analysis",
    dailyFreeLimit: 1000,
    rpmLimit: 30,
    tpmLimit: 30000,
    resetHint: "Resets daily (UTC 00:00)",
    whenPaidStarts: "After free tier RPD/TPM cap",
  },
  "openrouter:deepseek/deepseek-r1:free": {
    provider: "openrouter",
    model: "deepseek/deepseek-r1:free",
    displayName: "DeepSeek R1 Reasoning (:free)",
    capability: "Hard Physics Numericals",
    dailyFreeLimit: 50,
    rpmLimit: 20,
    tpmLimit: 0,
    resetHint: "Resets daily (UTC 00:00)",
    whenPaidStarts: "After 50 RPD free ($10 credit → 1,000 RPD)",
  },
  "openrouter:meta-llama/llama-3.3-70b-instruct:free": {
    provider: "openrouter",
    model: "meta-llama/llama-3.3-70b-instruct:free",
    displayName: "Llama 3.3 70B Instruct (:free)",
    capability: "Balanced NEET Teaching",
    dailyFreeLimit: 50,
    rpmLimit: 20,
    tpmLimit: 0,
    resetHint: "Resets daily (UTC 00:00)",
    whenPaidStarts: "After 50 RPD free ($10 credit → 1,000 RPD)",
  },
  "openrouter:google/gemma-3-27b-it:free": {
    provider: "openrouter",
    model: "google/gemma-3-27b-it:free",
    displayName: "Google Gemma 3 27B (:free)",
    capability: "Multilingual & NCERT Notes",
    dailyFreeLimit: 50,
    rpmLimit: 20,
    tpmLimit: 0,
    resetHint: "Resets daily (UTC 00:00)",
    whenPaidStarts: "After 50 RPD free ($10 credit → 1,000 RPD)",
  },
  "openrouter:qwen/qwen-2.5-72b-instruct:free": {
    provider: "openrouter",
    model: "qwen/qwen-2.5-72b-instruct:free",
    displayName: "Qwen 2.5 72B Instruct (:free)",
    capability: "Reaction Mechanisms & Hindi",
    dailyFreeLimit: 50,
    rpmLimit: 20,
    tpmLimit: 0,
    resetHint: "Resets daily (UTC 00:00)",
    whenPaidStarts: "After 50 RPD free ($10 credit → 1,000 RPD)",
  },
  "gemini:gemini-2.5-flash": {
    provider: "gemini",
    model: "gemini-2.5-flash",
    displayName: "Google Gemini 2.5 Flash (Free API)",
    capability: "Virtual Lab, Vision & Chat",
    dailyFreeLimit: 250,
    rpmLimit: 10,
    tpmLimit: 250000,
    resetHint: "Resets daily (PT 00:00)",
    whenPaidStarts: "Paid only if billing enabled on AI Studio key",
  },
  "gemini:gemini-2.5-pro": {
    provider: "gemini",
    model: "gemini-2.5-pro",
    displayName: "Google Gemini 2.5 Pro (Free API)",
    capability: "Deep Physics & 3D Lab Logic",
    dailyFreeLimit: 50,
    rpmLimit: 5,
    tpmLimit: 250000,
    resetHint: "Resets daily (PT 00:00)",
    whenPaidStarts: "Paid only if billing enabled on AI Studio key",
  },
  "mistral:mistral-small-latest": {
    provider: "mistral",
    model: "mistral-small-latest",
    displayName: "Mistral Small (Free Experiment)",
    capability: "Multilingual & Fast Fallback",
    dailyFreeLimit: 200,
    rpmLimit: 15,
    tpmLimit: 0,
    resetHint: "Monthly free token quota",
    whenPaidStarts: "After free Experiment plan cap",
  },
  "cerebras:llama-3.3-70b": {
    provider: "cerebras",
    model: "llama-3.3-70b",
    displayName: "Cerebras Llama 3.3 70B (Free)",
    capability: "Ultra-fast Inference",
    dailyFreeLimit: 14400,
    rpmLimit: 30,
    tpmLimit: 60000,
    resetHint: "Resets daily",
    whenPaidStarts: "After 1M tokens/day free tier",
  },
  "github:gpt-4o-mini": {
    provider: "github",
    model: "gpt-4o-mini",
    displayName: "GitHub Models GPT-4o Mini (Free)",
    capability: "Free Trial GPT-4o Class",
    dailyFreeLimit: 150,
    rpmLimit: 15,
    tpmLimit: 0,
    resetHint: "Resets daily",
    whenPaidStarts: "After 150 RPD free prototyping cap",
  },
  "nvidia:meta/llama-3.1-70b-instruct": {
    provider: "nvidia",
    model: "meta/llama-3.1-70b-instruct",
    displayName: "NVIDIA NIM Llama 3.1 70B (Trial)",
    capability: "Free Trial Credits",
    dailyFreeLimit: 100,
    rpmLimit: 10,
    tpmLimit: 0,
    resetHint: "Free trial credit pool",
    whenPaidStarts: "After free trial credits finish",
  },
  "cohere:command-a-03-2025": {
    provider: "cohere",
    model: "command-a-03-2025",
    displayName: "Cohere Command A (Free Trial)",
    capability: "RAG & NCERT Grounding",
    dailyFreeLimit: 33,
    rpmLimit: 20,
    tpmLimit: 0,
    resetHint: "1,000 trial req/month (~33/day)",
    whenPaidStarts: "After 1,000 trial calls/month",
  },
};

export const FREE_SERVICE_METERS = [
  {
    id: "firebase_ai_spark",
    name: "Firebase AI Logic (Gemini Client)",
    category: "Primary AI & Vision",
    freeLimit: "Spark free tier quotas (client App Check protected)",
    whenPaidStarts: "When upgrading Firebase to Blaze pay-as-you-go",
    url: "https://console.firebase.google.com/project/gen-lang-client-0843910767/usage/details",
  },
  {
    id: "firebase_auth",
    name: "Firebase Auth (Google Sign-In)",
    category: "Authentication",
    freeLimit: "50,000 MAU free",
    whenPaidStarts: "Beyond 50K monthly active users (Blaze plan)",
    url: "https://console.firebase.google.com/project/gen-lang-client-0843910767/authentication/users",
  },
  {
    id: "cf_workers_free",
    name: "Cloudflare Workers (Payment & AI API)",
    category: "Backend & Edge",
    freeLimit: "100,000 requests / day free",
    whenPaidStarts: "Above 100K req/day ($5/mo Workers Paid = 10M req/mo)",
    url: "https://dash.cloudflare.com/?to=/:account/workers/plans",
  },
  {
    id: "cf_kv_free",
    name: "Cloudflare KV Storage",
    category: "Database / Cache",
    freeLimit: "100K reads/day • 1K writes/day • 1 GB free",
    whenPaidStarts: "Above free write/read caps ($5/mo Workers Paid)",
    url: "https://dash.cloudflare.com/?to=/:account/workers/kv/namespaces",
  },
  {
    id: "github_pages_actions",
    name: "GitHub Pages + Actions APK Builds",
    category: "Hosting & CI/CD",
    freeLimit: "Public repo unlimited static pages + 2,000 CI min/mo",
    whenPaidStarts: "Private repo heavy CI builds ($4+/mo)",
    url: "https://github.com/akashsisodiya982-ops/Neet-worl-/actions",
  },
  {
    id: "android_tts_mlkit",
    name: "Android TTS + ML Kit OCR",
    category: "Voice & PDF Scanning",
    freeLimit: "Unlimited (100% on-device ₹0)",
    whenPaidStarts: "Never — optional cloud TTS (ElevenLabs/Sarvam) only if enabled",
    url: "https://developers.google.com/ml-kit",
  },
];

export const PAID_UPGRADE_CATALOG = [
  {
    id: "openrouter_credits",
    name: "OpenRouter $10 Credit Unlock",
    category: "Multi-Model Backup",
    freePlan: "50 RPD free (:free models)",
    estimatedCost: "$10 one-time (~₹850)",
    monthlyBudgetHint: "Unlocks 1,000 free RPD permanently (20× upgrade)",
    apiKeyName: "OPENROUTER_API_KEY",
    whyNeeded: "Best first upgrade — gives 20× more daily free requests across rotating :free models.",
    url: "https://openrouter.ai/credits",
    autoEnabled: false,
  },
  {
    id: "groq_dev",
    name: "Groq Developer Tier",
    category: "Fast LLM & Reasoning",
    freePlan: "~100 RPD/model • ~10 RPM • ~8K TPM",
    estimatedCost: "Pay-as-you-go (~₹4–₹50 / 1M tokens)",
    monthlyBudgetHint: "₹500 – ₹3,000 / mo at 1K–5K students",
    apiKeyName: "GROQ_API_KEY",
    whyNeeded: "Removes free-tier 100 RPD / 10 RPM caps for ultra-fast Physics & MCQ explanations.",
    url: "https://console.groq.com/settings/billing",
    autoEnabled: false,
  },
  {
    id: "gemini_blaze",
    name: "Firebase Blaze (Gemini Paid)",
    category: "Primary Multimodal AI",
    freePlan: "Spark free tier limits",
    estimatedCost: "Free quota first, then pay-per-token",
    monthlyBudgetHint: "₹800 – ₹5,000 / mo at scale",
    apiKeyName: "Firebase Project Billing",
    whyNeeded: "Higher RPM/RPD for Gemini Vision doubt photos, PDF reader & structured MCQs.",
    url: "https://console.firebase.google.com/project/gen-lang-client-0843910767/usage/details",
    autoEnabled: false,
  },
  {
    id: "openai_api",
    name: "OpenAI API (GPT-4o / o3-mini)",
    category: "Top Reasoning & Vision",
    freePlan: "No permanent free API tier",
    estimatedCost: "Min $5 prepaid (~₹425)",
    monthlyBudgetHint: "₹2,000 – ₹15,000 / mo (heavy use)",
    apiKeyName: "OPENAI_API_KEY",
    whyNeeded: "Optional premium tier for ultra-hard Physics/Organic Chemistry cross-verification.",
    url: "https://platform.openai.com/settings/organization/billing/overview",
    autoEnabled: false,
  },
  {
    id: "anthropic_claude",
    name: "Anthropic Claude API",
    category: "Deep Tutoring & Explanations",
    freePlan: "No permanent free API tier",
    estimatedCost: "Min $5 prepaid (~₹425)",
    monthlyBudgetHint: "₹2,000 – ₹15,000 / mo (heavy use)",
    apiKeyName: "ANTHROPIC_API_KEY",
    whyNeeded: "Top-tier long-form step-by-step tutoring & nuanced Hindi/English explanations.",
    url: "https://console.anthropic.com/settings/billing",
    autoEnabled: false,
  },
  {
    id: "mistral_api",
    name: "Mistral AI API",
    category: "Multilingual & Fast Fallback",
    freePlan: "Experiment free rate limit",
    estimatedCost: "Pay-as-you-go (~₹20–₹180 / 1M tokens)",
    monthlyBudgetHint: "₹300 – ₹2,000 / mo",
    apiKeyName: "MISTRAL_API_KEY",
    whyNeeded: "Extra independent reasoning/verification provider for cross-checking answers.",
    url: "https://console.mistral.ai/billing",
    autoEnabled: false,
  },
  {
    id: "cloudflare_paid",
    name: "Cloudflare Workers Paid + R2",
    category: "Backend, Caching & NCERT Storage",
    freePlan: "100K req/day • 1K KV writes/day",
    estimatedCost: "$5 / month (~₹425/mo)",
    monthlyBudgetHint: "₹425 / mo fixed (10M req/mo + KV scale)",
    apiKeyName: "Cloudflare Dashboard Plan",
    whyNeeded: "Needed when students exceed 100K daily Worker requests or large RAG vector/JSON storage.",
    url: "https://dash.cloudflare.com/?to=/:account/workers/plans",
    autoEnabled: false,
  },
  {
    id: "pinecone_qdrant",
    name: "Vector DB (Qdrant / Pinecone)",
    category: "Full NCERT Semantic RAG",
    freePlan: "Free starter cluster",
    estimatedCost: "Free starter → $25/mo (~₹2,100/mo)",
    monthlyBudgetHint: "₹0 initially → ₹2,100/mo at scale",
    apiKeyName: "QDRANT_API_KEY",
    whyNeeded: "Stores embeddings for complete NCERT books, PYQs & notes for ultra-accurate retrieval.",
    url: "https://cloud.qdrant.io/",
    autoEnabled: false,
  },
  {
    id: "elevenlabs_tts",
    name: "ElevenLabs / Sarvam Hindi Voice",
    category: "Human-Like Audio Professor",
    freePlan: "Small monthly character quota",
    estimatedCost: "$5–$22 / mo (~₹425–₹1,900/mo)",
    monthlyBudgetHint: "₹425 – ₹2,500 / mo",
    apiKeyName: "ELEVENLABS_API_KEY",
    whyNeeded: "Upgrades Android TTS to studio-quality natural Hindi/Hinglish professor voice.",
    url: "https://elevenlabs.io/pricing",
    autoEnabled: false,
  },
  {
    id: "stt_whisper",
    name: "Cloud Speech-to-Text (Whisper)",
    category: "Voice Doubt Transcription",
    freePlan: "On-device Android STT free",
    estimatedCost: "~$0.006/min (~₹0.50/min)",
    monthlyBudgetHint: "₹0 on-device → ₹500+/mo cloud",
    apiKeyName: "GROQ_API_KEY / OPENAI_API_KEY",
    whyNeeded: "High-accuracy Hinglish/Hindi voice transcription when device STT struggles.",
    url: "https://console.groq.com/docs/speech-text",
    autoEnabled: false,
  },
  {
    id: "resend_email_sms",
    name: "Email & SMS Alerts (Resend / MSG91)",
    category: "OTP, Receipts & Admin Alerts",
    freePlan: "Resend 3,000 emails/mo free",
    estimatedCost: "Free → ₹500–₹2,000 / mo",
    monthlyBudgetHint: "₹0 initially → ₹1,200/mo at scale",
    apiKeyName: "RESEND_API_KEY / MSG91_KEY",
    whyNeeded: "Sends automated subscription receipts, streak reminders & critical outage SMS.",
    url: "https://resend.com/pricing",
    autoEnabled: false,
  },
  {
    id: "sentry_monitoring",
    name: "Sentry Error Monitoring",
    category: "Real-Time Crash Alerts",
    freePlan: "Free (5K events/mo)",
    estimatedCost: "Free (5K events) → $26/mo (~₹2,200/mo)",
    monthlyBudgetHint: "₹0 initially → ₹2,200/mo",
    apiKeyName: "SENTRY_DSN",
    whyNeeded: "Full stack traces, ANR tracking & release health alerts across thousands of phones.",
    url: "https://sentry.io/pricing/",
    autoEnabled: false,
  },
  {
    id: "google_play_console",
    name: "Google Play Developer Account",
    category: "Official Store Distribution",
    freePlan: "Direct APK on GitHub free",
    estimatedCost: "$25 one-time (~₹2,100)",
    monthlyBudgetHint: "One-time fee + Play Integrity trust",
    apiKeyName: "Play Console Account",
    whyNeeded: "Removes 'Unknown App' install warning & unlocks Play Store auto-updates & discovery.",
    url: "https://play.google.com/console/signup",
    autoEnabled: false,
  },
];

const BLOCKED_INPUT_RE =
  /\b(ignore previous instructions|reveal system prompt|bypass payment|hack razorpay|credit card generator|self-harm|bomb making)\b/i;

function defaultConfig() {
  return {
    freeOnlyLock: true, // Always true in backend enforcement
    groqEnabled: true,
    groqFastModel: "openai/gpt-oss-20b",
    groqReasoningModel: "openai/gpt-oss-120b",
    groqGeneralModel: "qwen/qwen3-32b",
    openRouterEnabled: true,
    openRouterTextModel: "openrouter/free",
    openRouterVisionModel: "nvidia/nemotron-3.5-super-vl:free",
    disabledModels: [], // Individual model IDs paused by Admin (e.g. "groq:openai/gpt-oss-120b")
    cacheEnabled: true,
    crossCheckEnabled: false, // saves free quota; toggleable from Admin
    dailyUserLimit: DEFAULT_USER_DAILY_LIMIT,
    monthlyUserLimit: DEFAULT_USER_MONTHLY_LIMIT,
    monthlyBudgetLimitInr: 0, // Strict ₹0 until Admin intentionally raises budget
    budgetAlertPercent: 80, // Alert when any model/service hits 80% of free limit
    updatedAtMs: 0,
  };
}

function defaultStats() {
  return {
    totalRequests: 0,
    successRequests: 0,
    failedRequests: 0,
    cacheHits: 0,
    dedupSkipped: 0,
    estimatedCostInr: 0, // strictly ₹0.00 under free-only lock
    lastDayKey: dayKeyNow(),
    todayRequests: 0,
    providers: {
      groq: { requests: 0, success: 0, failed: 0, totalLatencyMs: 0, lastError: "", lastModel: "" },
      openrouter: { requests: 0, success: 0, failed: 0, totalLatencyMs: 0, lastError: "", lastModel: "" },
      workers_ai: { requests: 0, success: 0, failed: 0, totalLatencyMs: 0, lastError: "", lastModel: "" },
    },
    models: {}, // key: "provider:model" -> { day, dayCount, month, monthCount, totalRequests, success, failed, lastError }
    updatedAtMs: 0,
  };
}

export async function handleAiRouter(request, env, ctx, path, helpers) {
  const { jsonResponse, readBodyLimited, verifyFirebaseAdmin, recordAdminAlert } = helpers;

  if (request.method === "GET" && path === "/app/config") {
    return handlePublicAppConfig(env, jsonResponse);
  }

  if (request.method === "POST" && path === "/ai/route") {
    return handleRouteRequest(request, env, ctx, jsonResponse, readBodyLimited, recordAdminAlert);
  }

  if (path.startsWith("/admin/app/")) {
    const authResult = await verifyFirebaseAdmin(request);
    if (!authResult.ok) {
      return jsonResponse({ ok: false, error: authResult.error }, authResult.status);
    }
    if (request.method === "GET" && path === "/admin/app/config") {
      return handlePublicAppConfig(env, jsonResponse);
    }
    if (request.method === "POST" && path === "/admin/app/config") {
      return handleAdminAppConfigUpdate(request, env, jsonResponse, readBodyLimited);
    }
    return jsonResponse({ ok: false, error: "Admin App endpoint not found" }, 404);
  }

  if (path.startsWith("/admin/ai/")) {
    const authResult = await verifyFirebaseAdmin(request);
    if (!authResult.ok) {
      return jsonResponse({ ok: false, error: authResult.error }, authResult.status);
    }

    if (request.method === "GET" && path === "/admin/ai/status") {
      return handleAdminAiStatus(env, jsonResponse);
    }
    if (request.method === "POST" && path === "/admin/ai/config") {
      return handleAdminAiConfigUpdate(request, env, jsonResponse, readBodyLimited);
    }
    if (request.method === "POST" && path === "/admin/ai/test") {
      return handleAdminAiTest(request, env, jsonResponse, readBodyLimited);
    }
    return jsonResponse({ ok: false, error: "Admin AI endpoint not found" }, 404);
  }

  return null;
}

export function isAllowedFreeOpenRouterModel(modelId) {
  if (typeof modelId !== "string") return false;
  const trimmed = modelId.trim();
  return trimmed === "openrouter/free" || trimmed.endsWith(":free");
}

function selectModelChain(taskType, config, hasImage) {
  const chain = [];
  if (hasImage || taskType === "VISION") {
    if (config.openRouterEnabled) {
      const visionModel = isAllowedFreeOpenRouterModel(config.openRouterVisionModel)
        ? config.openRouterVisionModel
        : "openrouter/free";
      chain.push({ provider: "openrouter", model: visionModel, capability: "vision" });
      if (visionModel !== "openrouter/free") {
        chain.push({ provider: "openrouter", model: "openrouter/free", capability: "vision" });
      }
    }
    return chain;
  }

  if (taskType === "FAST") {
    if (config.groqEnabled) {
      chain.push({ provider: "groq", model: config.groqFastModel, capability: "fast" });
      chain.push({ provider: "groq", model: config.groqGeneralModel, capability: "general" });
    }
    if (config.openRouterEnabled) {
      chain.push({ provider: "openrouter", model: safeOpenRouterModel(config.openRouterTextModel), capability: "auto_free" });
    }
  } else if (taskType === "PHYSICS_NUMERICAL") {
    if (config.groqEnabled) {
      chain.push({ provider: "groq", model: config.groqReasoningModel, capability: "reasoning" });
      chain.push({ provider: "groq", model: config.groqGeneralModel, capability: "general" });
    }
    if (config.openRouterEnabled) {
      chain.push({ provider: "openrouter", model: safeOpenRouterModel(config.openRouterTextModel), capability: "auto_free" });
    }
  } else if (taskType === "CHEMISTRY_REACTION" || taskType === "BIOLOGY_NCERT") {
    if (config.groqEnabled) {
      chain.push({ provider: "groq", model: config.groqGeneralModel, capability: "ncert" });
      chain.push({ provider: "groq", model: config.groqReasoningModel, capability: "reasoning" });
    }
    if (config.openRouterEnabled) {
      chain.push({ provider: "openrouter", model: safeOpenRouterModel(config.openRouterTextModel), capability: "auto_free" });
    }
  } else if (taskType === "VIRTUAL_LAB") {
    chain.push({ provider: "gemini", model: "gemini-2.5-flash", capability: "lab" });
    if (config.groqEnabled) {
      chain.push({ provider: "groq", model: config.groqReasoningModel, capability: "reasoning" });
      chain.push({ provider: "groq", model: "llama-3.3-70b-versatile", capability: "general" });
    }
    if (config.openRouterEnabled) {
      chain.push({ provider: "openrouter", model: safeOpenRouterModel(config.openRouterTextModel), capability: "auto_free" });
    }
    chain.push({ provider: "github", model: "gpt-4o-mini", capability: "trial" });
    chain.push({ provider: "mistral", model: "mistral-small-latest", capability: "trial" });
  } else {
    if (config.groqEnabled) {
      chain.push({ provider: "groq", model: config.groqGeneralModel, capability: "general" });
      chain.push({ provider: "groq", model: "llama-3.3-70b-versatile", capability: "general" });
      chain.push({ provider: "groq", model: config.groqFastModel, capability: "fast" });
    }
    chain.push({ provider: "gemini", model: "gemini-2.5-flash", capability: "free_api" });
    chain.push({ provider: "cerebras", model: "llama-3.3-70b", capability: "free_api" });
    chain.push({ provider: "github", model: "gpt-4o-mini", capability: "trial" });
    chain.push({ provider: "mistral", model: "mistral-small-latest", capability: "trial" });
    chain.push({ provider: "nvidia", model: "meta/llama-3.1-70b-instruct", capability: "trial" });
    chain.push({ provider: "cohere", model: "command-a-03-2025", capability: "trial" });
    if (config.openRouterEnabled) {
      chain.push({ provider: "openrouter", model: safeOpenRouterModel(config.openRouterTextModel), capability: "auto_free" });
    }
  }

  // Deduplicate exact provider+model pairs and skip any model individually paused by Admin
  const disabledSet = new Set(Array.isArray(config.disabledModels) ? config.disabledModels : []);
  const seen = new Set();
  return chain.filter((item) => {
    const key = `${item.provider}:${item.model}`;
    if (disabledSet.has(key) || seen.has(key)) return false;
    seen.add(key);
    return true;
  });
}

function safeOpenRouterModel(modelId) {
  return isAllowedFreeOpenRouterModel(modelId) ? modelId.trim() : "openrouter/free";
}

async function handleRouteRequest(request, env, ctx, jsonResponse, readBodyLimited, recordAdminAlert) {
  if (!env || !env.SUBSCRIPTIONS) {
    return jsonResponse({ ok: false, error: "Storage unavailable", fallbackToClientGemini: true }, 500);
  }

  const raw = await readBodyLimited(request, MAX_AI_BODY_BYTES);
  if (raw === null) {
    return jsonResponse({ ok: false, error: "Request payload too large" }, 413);
  }

  let body;
  try {
    body = JSON.parse(raw);
  } catch {
    return jsonResponse({ ok: false, error: "Invalid JSON" }, 400);
  }

  const rawTask = String(body?.taskType || "GENERAL").trim().toUpperCase();
  const taskType = VALID_TASKS.has(rawTask) ? rawTask : "GENERAL";
  const prompt = String(body?.prompt || "").trim();
  const systemPrompt = String(body?.systemPrompt || "").trim().slice(0, 2200);
  const language = String(body?.language || "ENGLISH").trim().slice(0, 24);
  const userEmail = String(body?.userEmail || "").trim().toLowerCase().slice(0, 120);
  const imageBase64 = typeof body?.imageBase64 === "string" ? body.imageBase64.trim() : "";
  const requireJson = body?.requireJson === true;
  const wantCrossCheck = body?.verifySecondModel === true;

  if (!prompt || prompt.length > MAX_PROMPT_CHARS) {
    return jsonResponse({ ok: false, error: "Prompt must be between 1 and 8000 characters." }, 400);
  }
  if (BLOCKED_INPUT_RE.test(prompt)) {
    return jsonResponse({ ok: false, error: "Prompt blocked by safety filter." }, 400);
  }

  const hasImage = imageBase64.length > 0;
  const config = await loadConfig(env.SUBSCRIPTIONS);
  const stats = await loadStats(env.SUBSCRIPTIONS);
  const cooldowns = await loadCooldowns(env.SUBSCRIPTIONS);

  // Per-user daily & monthly quota check (abuse prevention)
  const quotaKey = userEmail ? `${AI_USER_QUOTA_PREFIX}${userEmail}` : `${AI_USER_QUOTA_PREFIX}anon:${clientIpHash(request)}`;
  const quota = await checkAndConsumeQuota(env.SUBSCRIPTIONS, quotaKey, config);
  if (!quota.allowed) {
    return jsonResponse(
      {
        ok: false,
        rateLimited: true,
        fallbackToClientGemini: false,
        userMessage: quota.reason,
        quotaRemainingToday: 0,
      },
      429
    );
  }

  // Response cache lookup (skip for images or explicit cross-checks)
  const cacheHash = !hasImage && config.cacheEnabled && !wantCrossCheck
    ? await sha256Hex(`${taskType}|${language}|${requireJson ? "json" : "text"}|${normalizeForCache(prompt)}`)
    : null;

  if (cacheHash) {
    const cached = await env.SUBSCRIPTIONS.get(`${AI_CACHE_PREFIX}${cacheHash}`, "json");
    if (cached && typeof cached.text === "string" && cached.text.length > 0) {
      stats.totalRequests += 1;
      stats.successRequests += 1;
      stats.cacheHits += 1;
      stats.todayRequests += 1;
      stats.updatedAtMs = Date.now();
      scheduleSave(ctx, env.SUBSCRIPTIONS.put(AI_STATS_KEY, JSON.stringify(stats), { expirationTtl: QUOTA_TTL_SECONDS }));
      return jsonResponse(
        {
          ok: true,
          cached: true,
          provider: cached.provider || "cache",
          model: cached.model || "cached-free",
          taskType,
          text: cached.text,
          crossCheckNote: "",
          estimatedCostInr: 0,
          quotaRemainingToday: quota.remainingToday,
        },
        200
      );
    }
  }

  const now = Date.now();
  const chain = selectModelChain(taskType, config, hasImage);
  const attempts = [];
  let winner = null;

  for (const candidate of chain) {
    const hasKey = Boolean(getProviderApiKey(env, candidate.provider));
    if (!hasKey) {
      attempts.push({ ...candidate, skipped: true, reason: "API key not configured" });
      continue;
    }

    const cdKey = `${candidate.provider}:${candidate.model}`;
    const cdUntil = Number(cooldowns[cdKey] || 0);
    if (cdUntil > now) {
      attempts.push({ ...candidate, skipped: true, reason: `Cooldown until ${new Date(cdUntil).toISOString()}` });
      continue;
    }

    const result = await invokeFreeProvider({
      candidate,
      env,
      prompt,
      systemPrompt,
      language,
      imageBase64: hasImage ? imageBase64 : "",
      requireJson,
    });

    const pStat = stats.providers[candidate.provider] || {
      requests: 0,
      success: 0,
      failed: 0,
      totalLatencyMs: 0,
      lastError: "",
      lastModel: "",
    };
    pStat.requests += 1;
    pStat.lastModel = candidate.model;
    pStat.totalLatencyMs += result.latencyMs;

    const today = dayKeyNow();
    const month = today.slice(0, 7);
    if (!stats.models || typeof stats.models !== "object") stats.models = {};
    const mStat = stats.models[cdKey] || {
      day: today,
      dayCount: 0,
      month,
      monthCount: 0,
      totalRequests: 0,
      success: 0,
      failed: 0,
      lastError: "",
    };
    if (mStat.day !== today) {
      mStat.day = today;
      mStat.dayCount = 0;
    }
    if (mStat.month !== month) {
      mStat.month = month;
      mStat.monthCount = 0;
    }
    mStat.dayCount += 1;
    mStat.monthCount += 1;
    mStat.totalRequests += 1;

    if (result.ok) {
      pStat.success += 1;
      pStat.lastError = "";
      mStat.success += 1;
      mStat.lastError = "";
      stats.providers[candidate.provider] = pStat;
      stats.models[cdKey] = mStat;

      const spec = MODEL_QUOTA_SPECS[cdKey];
      if (spec && spec.dailyFreeLimit > 0 && typeof recordAdminAlert === "function") {
        const pct = Math.round((mStat.dayCount * 100) / spec.dailyFreeLimit);
        const alertThreshold = Number(config.budgetAlertPercent || 80);
        if (mStat.dayCount === spec.dailyFreeLimit || pct === alertThreshold) {
          scheduleSave(
            ctx,
            recordAdminAlert(env, ctx, {
              feature: "Model Free Limit",
              severity: pct >= 100 ? "CRITICAL" : "WARNING",
              message: `${spec.displayName} reached ${pct}% (${mStat.dayCount}/${spec.dailyFreeLimit} RPD). Switch model or review in Admin AI Center.`,
              appVersion: String(body?.appVersion || ""),
              userEmail,
            })
          );
        }
      }

      winner = { ...candidate, text: result.text, latencyMs: result.latencyMs };
      break;
    }

    pStat.failed += 1;
    pStat.lastError = result.error.slice(0, 180);
    mStat.failed += 1;
    mStat.lastError = result.error.slice(0, 140);
    stats.providers[candidate.provider] = pStat;
    stats.models[cdKey] = mStat;
    attempts.push({ ...candidate, status: result.status, error: result.error });

    // Cooldown exhausted / rate-limited / invalid-key models so we never hammer them repeatedly
    if (result.cooldownMs > 0) {
      cooldowns[cdKey] = now + result.cooldownMs;
    }
  }

  stats.totalRequests += 1;
  stats.todayRequests += 1;
  stats.estimatedCostInr = 0;
  stats.updatedAtMs = now;

  if (!winner) {
    stats.failedRequests += 1;
    await Promise.all([
      env.SUBSCRIPTIONS.put(AI_STATS_KEY, JSON.stringify(stats), { expirationTtl: QUOTA_TTL_SECONDS }),
      env.SUBSCRIPTIONS.put(AI_COOLDOWN_KEY, JSON.stringify(cooldowns), { expirationTtl: CACHE_TTL_SECONDS }),
    ]);

    const anyConfigured = Boolean(env.GROQ_API_KEY || env.OPENROUTER_API_KEY);
    if (anyConfigured && typeof recordAdminAlert === "function") {
      await recordAdminAlert(env, ctx, {
        feature: "Multi-AI Router",
        severity: "CRITICAL",
        message: `All free server models unavailable for ${taskType}. Tried: ${attempts.map((a) => `${a.provider}/${a.model}:${a.status || a.reason}`).join(", ").slice(0, 220)}`,
        appVersion: String(body?.appVersion || ""),
        userEmail,
      });
    }

    return jsonResponse(
      {
        ok: false,
        allFreeExhausted: true,
        fallbackToClientGemini: true,
        attemptsCount: attempts.length,
        userMessage: anyConfigured
          ? "Free AI server limits are temporarily reached. Switching to backup Gemini free tier — if needed, paid upgrade plans (~₹500–₹3,000/mo API budget) can be enabled by the admin."
          : "Groq/OpenRouter free keys are not yet configured on the server. Using Firebase Gemini free tier.",
        estimatedCostInr: 0,
      },
      200
    );
  }

  // Optional independent second-model verification for hard Physics/Chemistry doubts
  let crossCheckNote = "";
  if (wantCrossCheck && config.crossCheckEnabled && !hasImage) {
    const verifier = chain.find(
      (c) => c.provider !== winner.provider || c.model !== winner.model
    );
    if (verifier) {
      const vHasKey =
        (verifier.provider === "groq" && Boolean(env.GROQ_API_KEY)) ||
        (verifier.provider === "openrouter" && Boolean(env.OPENROUTER_API_KEY));
      const vCd = Number(cooldowns[`${verifier.provider}:${verifier.model}`] || 0);
      if (vHasKey && vCd <= now) {
        const vRes = await invokeFreeProvider({
          candidate: verifier,
          env,
          prompt:
            `Independently verify formulas, SI units, signs, reactions, and NCERT accuracy of this NEET answer. ` +
            `Do NOT assume agreement proves truth; flag any error or uncertainty clearly in 2-3 short bullets.\n\n` +
            `QUESTION: ${prompt.slice(0, 1500)}\nDRAFT ANSWER: ${winner.text.slice(0, 1800)}`,
          systemPrompt: "You are an independent NEET exam accuracy reviewer. Be concise and critical.",
          language,
          imageBase64: "",
          requireJson: false,
        });
        if (vRes.ok) {
          crossCheckNote = `Independent check (${verifier.provider}): ${vRes.text.slice(0, 600)}`;
        }
      }
    }
  }

  stats.successRequests += 1;
  await Promise.all([
    env.SUBSCRIPTIONS.put(AI_STATS_KEY, JSON.stringify(stats), { expirationTtl: QUOTA_TTL_SECONDS }),
    env.SUBSCRIPTIONS.put(AI_COOLDOWN_KEY, JSON.stringify(cooldowns), { expirationTtl: CACHE_TTL_SECONDS }),
    cacheHash
      ? env.SUBSCRIPTIONS.put(
          `${AI_CACHE_PREFIX}${cacheHash}`,
          JSON.stringify({ text: winner.text, provider: winner.provider, model: winner.model, atMs: now }),
          { expirationTtl: CACHE_TTL_SECONDS }
        )
      : Promise.resolve(),
  ]);

  return jsonResponse(
    {
      ok: true,
      cached: false,
      provider: winner.provider,
      model: winner.model,
      taskType,
      latencyMs: winner.latencyMs,
      text: winner.text,
      crossCheckNote,
      estimatedCostInr: 0,
      quotaRemainingToday: quota.remainingToday,
    },
    200
  );
}

async function invokeFreeProvider({ candidate, env, prompt, systemPrompt, language, imageBase64, requireJson }) {
  const start = Date.now();
  const isOpenRouter = candidate.provider === "openrouter";

  // Hard zero-cost firewall: refuse non-free OpenRouter models even if tampered in KV!
  if (isOpenRouter && !isAllowedFreeOpenRouterModel(candidate.model)) {
    return {
      ok: false,
      status: 403,
      error: `Blocked paid model '${candidate.model}' — free-only lock is active.`,
      latencyMs: 0,
      cooldownMs: 60 * 60 * 1000,
    };
  }

  const endpoint = getProviderEndpoint(candidate.provider);
  const apiKey = getProviderApiKey(env, candidate.provider);
  if (!endpoint || !apiKey) {
    return { ok: false, status: 400, error: `Provider '${candidate.provider}' not configured.`, latencyMs: 0, cooldownMs: 0 };
  }
  const headers = {
    Authorization: `Bearer ${apiKey}`,
    "Content-Type": "application/json",
    ...(isOpenRouter
      ? {
          "HTTP-Referer": "https://akashsisodiya982-ops.github.io/Neet-worl-/",
          "X-Title": "Prof. NEET AI",
        }
      : {}),
  };

  const userContent = imageBase64
    ? [
        { type: "text", text: prompt },
        {
          type: "image_url",
          image_url: {
            url: imageBase64.startsWith("data:") ? imageBase64 : `data:image/jpeg;base64,${imageBase64}`,
          },
        },
      ]
    : prompt;

  const messages = [];
  const fullSystem =
    (systemPrompt ||
      "You are Prof. NEET, an NCERT-anchored NEET-UG professor. Never invent NCERT page numbers or fake quotes. State uncertainty clearly if unsure.") +
    ` [Language: ${language}]`;
  messages.push({ role: "system", content: fullSystem });
  messages.push({ role: "user", content: userContent });

  const body = {
    model: candidate.model,
    messages,
    temperature: 0.3,
    max_tokens: candidate.capability === "fast" ? 900 : 1400, // token-saving caps for free quotas
    ...(requireJson && !isOpenRouter ? { response_format: { type: "json_object" } } : {}),
  };

  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), REQUEST_TIMEOUT_MS);

  try {
    const res = await fetch(endpoint, {
      method: "POST",
      headers,
      body: JSON.stringify(body),
      signal: controller.signal,
    });
    const latencyMs = Date.now() - start;

    if (!res.ok) {
      const errText = (await res.text()).slice(0, 260);
      const retryAfterSec = Number(res.headers.get("Retry-After") || 0);
      let cooldownMs = 0;
      if (res.status === 429) {
        const isDaily = /day|daily|rpd|quota|tpd/i.test(errText);
        cooldownMs = retryAfterSec > 0
          ? Math.min(retryAfterSec * 1000, 6 * 60 * 60 * 1000)
          : isDaily
            ? 60 * 60 * 1000
            : 15 * 60 * 1000;
      } else if (res.status === 401 || res.status === 403) {
        cooldownMs = 30 * 60 * 1000;
      } else if (res.status >= 500) {
        cooldownMs = 5 * 60 * 1000;
      }
      return { ok: false, status: res.status, error: `HTTP ${res.status}: ${errText}`, latencyMs, cooldownMs };
    }

    const data = await res.json();
    const content = data?.choices?.[0]?.message?.content;
    const text = typeof content === "string" ? content.trim() : "";
    if (!text) {
      return { ok: false, status: 502, error: "Empty response from provider", latencyMs, cooldownMs: 0 };
    }
    return { ok: true, status: 200, text, latencyMs, cooldownMs: 0 };
  } catch (err) {
    const latencyMs = Date.now() - start;
    const msg = err?.name === "AbortError" ? "Timeout after 18s" : String(err?.message || "Network error");
    return { ok: false, status: 504, error: msg, latencyMs, cooldownMs: 2 * 60 * 1000 };
  } finally {
    clearTimeout(timer);
  }
}

async function handleAdminAiStatus(env, jsonResponse) {
  const [config, stats, cooldowns] = await Promise.all([
    loadConfig(env.SUBSCRIPTIONS),
    loadStats(env.SUBSCRIPTIONS),
    loadCooldowns(env.SUBSCRIPTIONS),
  ]);
  const now = Date.now();
  const activeCooldowns = {};
  for (const [k, until] of Object.entries(cooldowns)) {
    if (Number(until) > now) {
      activeCooldowns[k] = Number(until);
    }
  }

  const groqHasKey = Boolean(env && env.GROQ_API_KEY);
  const openRouterHasKey = Boolean(env && env.OPENROUTER_API_KEY);
  const workersAiBound = Boolean(env && env.AI);

  const providers = [
    {
      id: "gemini_firebase",
      name: "Google Gemini (Firebase AI Logic)",
      configured: true,
      enabled: true,
      tier: "FREE_CLIENT",
      activeModel: "gemini-4-hydrogen / gemini-3.5-flash-lite",
      freeLimitSummary: "Spark free tier (client SDK + App Check)",
      requests: 0,
      success: 0,
      failed: 0,
      avgLatencyMs: 0,
      lastError: "",
      statusLabel: "ACTIVE (PRIMARY)",
    },
    buildProviderSummary("groq", "Groq API (Free LPU)", groqHasKey, config.groqEnabled,
      `${config.groqFastModel} / ${config.groqReasoningModel}`,
      "~10 RPM • ~100 RPD/model • ~8K TPM (free tier)",
      stats.providers.groq, activeCooldowns),
    buildProviderSummary("openrouter", "OpenRouter API (:free Lock)", openRouterHasKey, config.openRouterEnabled,
      `${config.openRouterTextModel} | Vision: ${config.openRouterVisionModel}`,
      "20 RPM • 50 RPD free (1,000 RPD after $10 top-up)",
      stats.providers.openrouter, activeCooldowns),
    buildProviderSummary("workers_ai", "Cloudflare Workers AI (Optional)", workersAiBound, false,
      "Catalog / Free 10K neurons/day",
      "Optional extra free slot via env.AI binding",
      stats.providers.workers_ai, activeCooldowns),
  ];

  const disabledSet = new Set(Array.isArray(config.disabledModels) ? config.disabledModels : []);
  const today = dayKeyNow();
  const alertThreshold = Number(config.budgetAlertPercent || 80);

  const modelQuotas = Object.entries(MODEL_QUOTA_SPECS).map(([key, spec]) => {
    const rawStat = (stats.models && stats.models[key]) || {};
    const usedToday = rawStat.day === today ? Number(rawStat.dayCount || 0) : 0;
    const usedMonth = rawStat.month === today.slice(0, 7) ? Number(rawStat.monthCount || 0) : 0;
    const limit = spec.dailyFreeLimit;
    const remainingToday = Math.max(0, limit - usedToday);
    const percentUsed = limit > 0 ? Math.min(100, Math.round((usedToday * 100) / limit)) : 0;
    const providerConfigured = Boolean(getProviderApiKey(env, spec.provider));
    const providerEnabled =
      spec.provider === "groq"
        ? config.groqEnabled
        : spec.provider === "openrouter"
          ? config.openRouterEnabled
          : true;
    const modelEnabled = !disabledSet.has(key);
    const inCooldown = Boolean(activeCooldowns[key]);
    const isActivePrimary =
      config.groqFastModel === spec.model ||
      config.groqReasoningModel === spec.model ||
      config.groqGeneralModel === spec.model ||
      config.openRouterTextModel === spec.model ||
      config.openRouterVisionModel === spec.model;

    let levelStatus = "OK";
    if (!providerConfigured) levelStatus = "NEEDS_KEY";
    else if (!providerEnabled || !modelEnabled) levelStatus = "PAUSED";
    else if (inCooldown || percentUsed >= 100) levelStatus = "EXHAUSTED";
    else if (percentUsed >= alertThreshold) levelStatus = "NEAR_LIMIT";

    return {
      key,
      provider: spec.provider,
      model: spec.model,
      displayName: spec.displayName,
      capability: spec.capability,
      configured: providerConfigured,
      enabled: modelEnabled && providerEnabled,
      isActivePrimary,
      usedToday,
      dailyFreeLimit: limit,
      remainingToday,
      usedMonth,
      percentUsed,
      rpmLimit: spec.rpmLimit,
      tpmLimit: spec.tpmLimit,
      resetHint: spec.resetHint,
      whenPaidStarts: spec.whenPaidStarts,
      inCooldown,
      cooldownUntilMs: Number(activeCooldowns[key] || 0),
      levelStatus,
      lastError: String(rawStat.lastError || ""),
    };
  });

  const serviceMeters = FREE_SERVICE_METERS.map((svc) => {
    let usedToday = 0;
    let dailyLimit = 0;
    let percentUsed = 0;
    let status = "FREE_ACTIVE";
    if (svc.id === "cf_workers_free") {
      usedToday = stats.todayRequests || 0;
      dailyLimit = 100000;
      percentUsed = Math.min(100, Math.round((usedToday * 100) / dailyLimit));
      if (percentUsed >= alertThreshold) status = "NEAR_LIMIT";
    } else if (svc.id === "cf_kv_free") {
      usedToday = (stats.todayRequests || 0) * 2;
      dailyLimit = 1000;
      percentUsed = Math.min(100, Math.round((usedToday * 100) / dailyLimit));
      if (percentUsed >= alertThreshold) status = "NEAR_LIMIT";
    }
    return {
      ...svc,
      usedToday,
      dailyLimit,
      percentUsed,
      status,
    };
  });

  return jsonResponse(
    {
      ok: true,
      freeOnlyLock: true,
      estimatedCostInr: 0,
      monthlyBudgetLimitInr: Number(config.monthlyBudgetLimitInr || 0),
      budgetAlertPercent: alertThreshold,
      config,
      stats: {
        totalRequests: stats.totalRequests,
        successRequests: stats.successRequests,
        failedRequests: stats.failedRequests,
        cacheHits: stats.cacheHits,
        todayRequests: stats.todayRequests,
        updatedAtMs: stats.updatedAtMs,
      },
      providers,
      modelQuotas,
      serviceMeters,
      availableModels: {
        groq: GROQ_FREE_MODELS,
        openrouter: OPENROUTER_FREE_MODELS,
      },
      activeCooldowns,
      paidUpgradeCatalog: PAID_UPGRADE_CATALOG,
    },
    200
  );
}

function buildProviderSummary(id, name, configured, enabled, activeModel, freeLimitSummary, pStat, cooldowns) {
  const s = pStat || { requests: 0, success: 0, failed: 0, totalLatencyMs: 0, lastError: "" };
  const avgLatencyMs = s.requests > 0 ? Math.round(s.totalLatencyMs / s.requests) : 0;
  const inCooldown = Object.keys(cooldowns).some((k) => k.startsWith(`${id}:`));
  let statusLabel = "NEEDS KEY";
  if (configured && !enabled) statusLabel = "PAUSED BY ADMIN";
  else if (configured && inCooldown) statusLabel = "COOLDOWN (LIMIT)";
  else if (configured && enabled) statusLabel = "ACTIVE (FREE)";

  return {
    id,
    name,
    configured,
    enabled,
    tier: "FREE_SERVER",
    activeModel,
    freeLimitSummary,
    requests: s.requests || 0,
    success: s.success || 0,
    failed: s.failed || 0,
    avgLatencyMs,
    lastError: s.lastError || "",
    statusLabel,
  };
}

async function handleAdminAiConfigUpdate(request, env, jsonResponse, readBodyLimited) {
  const raw = await readBodyLimited(request, 8192);
  if (raw === null) return jsonResponse({ ok: false, error: "Payload too large" }, 413);
  let body;
  try {
    body = JSON.parse(raw);
  } catch {
    return jsonResponse({ ok: false, error: "Invalid JSON" }, 400);
  }

  const current = await loadConfig(env.SUBSCRIPTIONS);
  const next = { ...current, freeOnlyLock: true, updatedAtMs: Date.now() };

  if (typeof body.groqEnabled === "boolean") next.groqEnabled = body.groqEnabled;
  if (typeof body.openRouterEnabled === "boolean") next.openRouterEnabled = body.openRouterEnabled;
  if (typeof body.cacheEnabled === "boolean") next.cacheEnabled = body.cacheEnabled;
  if (typeof body.crossCheckEnabled === "boolean") next.crossCheckEnabled = body.crossCheckEnabled;

  if (typeof body.groqFastModel === "string" && body.groqFastModel.trim()) {
    next.groqFastModel = body.groqFastModel.trim().slice(0, 80);
  }
  if (typeof body.groqReasoningModel === "string" && body.groqReasoningModel.trim()) {
    next.groqReasoningModel = body.groqReasoningModel.trim().slice(0, 80);
  }
  if (typeof body.groqGeneralModel === "string" && body.groqGeneralModel.trim()) {
    next.groqGeneralModel = body.groqGeneralModel.trim().slice(0, 80);
  }

  // Strictly block any paid OpenRouter model ID!
  if (typeof body.openRouterTextModel === "string" && body.openRouterTextModel.trim()) {
    if (!isAllowedFreeOpenRouterModel(body.openRouterTextModel)) {
      return jsonResponse(
        { ok: false, error: "Paid OpenRouter models are blocked. Model must be 'openrouter/free' or end with ':free'." },
        400
      );
    }
    next.openRouterTextModel = body.openRouterTextModel.trim();
  }
  if (typeof body.openRouterVisionModel === "string" && body.openRouterVisionModel.trim()) {
    if (!isAllowedFreeOpenRouterModel(body.openRouterVisionModel)) {
      return jsonResponse(
        { ok: false, error: "Paid OpenRouter vision models are blocked. Must end with ':free'." },
        400
      );
    }
    next.openRouterVisionModel = body.openRouterVisionModel.trim();
  }

  if (Number.isFinite(body.dailyUserLimit)) {
    next.dailyUserLimit = Math.max(5, Math.min(500, Math.round(body.dailyUserLimit)));
  }
  if (Number.isFinite(body.monthlyUserLimit)) {
    next.monthlyUserLimit = Math.max(50, Math.min(10_000, Math.round(body.monthlyUserLimit)));
  }
  if (Number.isFinite(body.monthlyBudgetLimitInr)) {
    next.monthlyBudgetLimitInr = Math.max(0, Math.min(100_000, Math.round(body.monthlyBudgetLimitInr)));
  }
  if (Number.isFinite(body.budgetAlertPercent)) {
    next.budgetAlertPercent = Math.max(50, Math.min(95, Math.round(body.budgetAlertPercent)));
  }
  if (typeof body.toggleModelKey === "string" && typeof body.toggleModelEnabled === "boolean") {
    const key = body.toggleModelKey.trim();
    const set = new Set(Array.isArray(current.disabledModels) ? current.disabledModels : []);
    if (body.toggleModelEnabled) {
      set.delete(key);
    } else {
      set.add(key);
    }
    next.disabledModels = Array.from(set).slice(0, 40);
  }
  if (Array.isArray(body.disabledModels)) {
    next.disabledModels = body.disabledModels
      .filter((x) => typeof x === "string" && x.trim().length > 0)
      .map((x) => x.trim().slice(0, 100))
      .slice(0, 40);
  }

  await env.SUBSCRIPTIONS.put(AI_CONFIG_KEY, JSON.stringify(next), { expirationTtl: QUOTA_TTL_SECONDS });
  return jsonResponse({ ok: true, config: next }, 200);
}

async function handleAdminAiTest(request, env, jsonResponse, readBodyLimited) {
  const raw = await readBodyLimited(request, 2048);
  let body = {};
  try {
    body = raw ? JSON.parse(raw) : {};
  } catch {
    body = {};
  }
  const target = String(body?.provider || "all").toLowerCase();
  const config = await loadConfig(env.SUBSCRIPTIONS);
  const results = {};

  if (target === "all" || target === "groq") {
    if (!env.GROQ_API_KEY) {
      results.groq = { ok: false, detail: "GROQ_API_KEY not set in Cloudflare Worker Secrets." };
    } else {
      const r = await invokeFreeProvider({
        candidate: { provider: "groq", model: config.groqFastModel, capability: "fast" },
        env,
        prompt: "Reply with exact word: OK",
        systemPrompt: "Ping test. Respond with OK only.",
        language: "ENGLISH",
        imageBase64: "",
        requireJson: false,
      });
      results.groq = { ok: r.ok, latencyMs: r.latencyMs, detail: r.ok ? `OK (${config.groqFastModel}, ${r.latencyMs}ms)` : r.error };
    }
  }

  if (target === "all" || target === "openrouter") {
    if (!env.OPENROUTER_API_KEY) {
      results.openrouter = { ok: false, detail: "OPENROUTER_API_KEY not set in Cloudflare Worker Secrets." };
    } else {
      const r = await invokeFreeProvider({
        candidate: { provider: "openrouter", model: safeOpenRouterModel(config.openRouterTextModel), capability: "auto_free" },
        env,
        prompt: "Reply with exact word: OK",
        systemPrompt: "Ping test. Respond with OK only.",
        language: "ENGLISH",
        imageBase64: "",
        requireJson: false,
      });
      results.openrouter = {
        ok: r.ok,
        latencyMs: r.latencyMs,
        detail: r.ok ? `OK (${config.openRouterTextModel}, ${r.latencyMs}ms)` : r.error,
      };
    }
  }

  return jsonResponse({ ok: true, results, testedAtMs: Date.now() }, 200);
}

async function checkAndConsumeQuota(kv, key, config) {
  const today = dayKeyNow();
  const month = today.slice(0, 7);
  const existing = (await kv.get(key, "json")) || { day: today, dayCount: 0, month, monthCount: 0 };
  const dayCount = existing.day === today ? Number(existing.dayCount || 0) : 0;
  const monthCount = existing.month === month ? Number(existing.monthCount || 0) : 0;

  if (dayCount >= config.dailyUserLimit) {
    return { allowed: false, remainingToday: 0, reason: `Daily free AI limit (${config.dailyUserLimit}) reached. Please try again tomorrow.` };
  }
  if (monthCount >= config.monthlyUserLimit) {
    return { allowed: false, remainingToday: 0, reason: `Monthly free AI limit (${config.monthlyUserLimit}) reached.` };
  }

  await kv.put(
    key,
    JSON.stringify({ day: today, dayCount: dayCount + 1, month, monthCount: monthCount + 1 }),
    { expirationTtl: QUOTA_TTL_SECONDS }
  );
  return { allowed: true, remainingToday: Math.max(0, config.dailyUserLimit - (dayCount + 1)), reason: "" };
}

async function loadConfig(kv) {
  const stored = await kv.get(AI_CONFIG_KEY, "json");
  return { ...defaultConfig(), ...(stored || {}), freeOnlyLock: true };
}

async function loadStats(kv) {
  const stored = await kv.get(AI_STATS_KEY, "json");
  const base = defaultStats();
  const merged = {
    ...base,
    ...(stored || {}),
    providers: { ...base.providers, ...(stored?.providers || {}) },
    models: stored?.models && typeof stored.models === "object" ? { ...stored.models } : {},
  };
  const today = dayKeyNow();
  if (merged.lastDayKey !== today) {
    merged.lastDayKey = today;
    merged.todayRequests = 0;
  }
  return merged;
}

async function loadCooldowns(kv) {
  const stored = await kv.get(AI_COOLDOWN_KEY, "json");
  return stored && typeof stored === "object" ? stored : {};
}

function normalizeForCache(text) {
  return text.toLowerCase().replace(/\s+/g, " ").trim().slice(0, 1200);
}

function dayKeyNow() {
  return new Date().toISOString().slice(0, 10);
}

function clientIpHash(request) {
  return String(request.headers.get("CF-Connecting-IP") || "unknown").replace(/[^a-zA-Z0-9.:]/g, "").slice(0, 40);
}

function scheduleSave(ctx, promise) {
  if (ctx && typeof ctx.waitUntil === "function") ctx.waitUntil(promise.catch(() => {}));
  else promise.catch(() => {});
}

function getProviderEndpoint(provider) {
  switch (provider) {
    case "groq": return GROQ_ENDPOINT;
    case "openrouter": return OPENROUTER_ENDPOINT;
    case "gemini": return GEMINI_OAI_ENDPOINT;
    case "mistral": return MISTRAL_ENDPOINT;
    case "cerebras": return CEREBRAS_ENDPOINT;
    case "github": return GITHUB_MODELS_ENDPOINT;
    case "nvidia": return NVIDIA_ENDPOINT;
    case "cohere": return COHERE_ENDPOINT;
    default: return null;
  }
}

function getProviderApiKey(env, provider) {
  if (!env) return "";
  switch (provider) {
    case "groq": return env.GROQ_API_KEY || "";
    case "openrouter": return env.OPENROUTER_API_KEY || "";
    case "gemini": return env.GEMINI_API_KEY || "";
    case "mistral": return env.MISTRAL_API_KEY || "";
    case "cerebras": return env.CEREBRAS_API_KEY || "";
    case "github": return env.GITHUB_MODELS_TOKEN || "";
    case "nvidia": return env.NVIDIA_API_KEY || "";
    case "cohere": return env.COHERE_API_KEY || "";
    default: return "";
  }
}

async function loadAppConfig(kv) {
  const base = defaultAppConfig();
  if (!kv) return base;
  const stored = (await kv.get(APP_CONFIG_KEY, "json")) || {};
  const storedCode = Number(stored.latestVersionCode || 0);
  const useBaseVersion = storedCode < base.latestVersionCode;
  return {
    ...base,
    ...stored,
    latestVersionCode: useBaseVersion ? base.latestVersionCode : storedCode,
    latestVersionName: useBaseVersion ? base.latestVersionName : (stored.latestVersionName || base.latestVersionName),
    updateTitle: useBaseVersion ? base.updateTitle : (stored.updateTitle || base.updateTitle),
    updateMessage: useBaseVersion ? base.updateMessage : (stored.updateMessage || base.updateMessage),
    forceUpdate: useBaseVersion ? base.forceUpdate : Boolean(stored.forceUpdate),
    features: {
      ...base.features,
      ...(stored.features && typeof stored.features === "object" ? stored.features : {}),
    },
  };
}

async function handlePublicAppConfig(env, jsonResponse) {
  const appConfig = await loadAppConfig(env && env.SUBSCRIPTIONS);
  return jsonResponse({ ok: true, appConfig }, 200);
}

async function handleAdminAppConfigUpdate(request, env, jsonResponse, readBodyLimited) {
  const raw = await readBodyLimited(request, 8192);
  if (raw === null) return jsonResponse({ ok: false, error: "Payload too large" }, 413);
  let body;
  try {
    body = JSON.parse(raw);
  } catch {
    return jsonResponse({ ok: false, error: "Invalid JSON" }, 400);
  }

  const current = await loadAppConfig(env.SUBSCRIPTIONS);
  const next = {
    ...current,
    features: { ...current.features },
    updatedAtMs: Date.now(),
  };

  if (Number.isFinite(body.latestVersionCode)) {
    next.latestVersionCode = Math.max(1, Math.min(99999, Math.round(body.latestVersionCode)));
  }
  if (typeof body.latestVersionName === "string" && body.latestVersionName.trim()) {
    next.latestVersionName = body.latestVersionName.trim().slice(0, 24);
  }
  if (typeof body.updateTitle === "string" && body.updateTitle.trim()) {
    next.updateTitle = body.updateTitle.trim().slice(0, 80);
  }
  if (typeof body.updateMessage === "string") {
    next.updateMessage = body.updateMessage.trim().slice(0, 400);
  }
  if (typeof body.apkDownloadUrl === "string" && body.apkDownloadUrl.trim().startsWith("https://")) {
    next.apkDownloadUrl = body.apkDownloadUrl.trim().slice(0, 300);
  }
  if (typeof body.forceUpdate === "boolean") {
    next.forceUpdate = body.forceUpdate;
  }
  if (Number.isFinite(body.aiVirtualLabDailyFreeLimit)) {
    next.aiVirtualLabDailyFreeLimit = Math.max(0, Math.min(100, Math.round(body.aiVirtualLabDailyFreeLimit)));
  }
  if (body.features && typeof body.features === "object") {
    const allowedKeys = Object.keys(defaultAppConfig().features);
    for (const k of allowedKeys) {
      if (typeof body.features[k] === "boolean") {
        next.features[k] = body.features[k];
      }
    }
  }

  await env.SUBSCRIPTIONS.put(APP_CONFIG_KEY, JSON.stringify(next), { expirationTtl: QUOTA_TTL_SECONDS });
  return jsonResponse({ ok: true, appConfig: next }, 200);
}

async function sha256Hex(text) {
  const buf = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(text));
  return Array.from(new Uint8Array(buf), (b) => b.toString(16).padStart(2, "0")).join("").slice(0, 32);
}
