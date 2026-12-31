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
const AI_ELEVENLABS_QUOTA_KEY = "ai:elevenlabs:quota";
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
const HUGGINGFACE_ENDPOINT = "https://router.huggingface.co/v1/chat/completions";
const SAMBANOVA_ENDPOINT = "https://api.sambanova.ai/v1/chat/completions";
const SILICONFLOW_ENDPOINT = "https://api.siliconflow.com/v1/chat/completions";
const ZHIPU_ENDPOINT = "https://open.bigmodel.cn/api/paas/v4/chat/completions";
const POLLINATIONS_ENDPOINT = "https://text.pollinations.ai/openai";
const ELEVENLABS_TTS_ENDPOINT = "https://api.elevenlabs.io/v1/text-to-speech/";
const ELEVENLABS_USER_SUB_ENDPOINT = "https://api.elevenlabs.io/v1/user/subscription";
const ELEVENLABS_FREE_MONTHLY_CHARS = 10_000;
const ELEVENLABS_DEFAULT_VOICE_ID = "21m00Tcm4TlvDq8ikWAM";
const ELEVENLABS_MAX_CHARS_PER_REQ = 1_200;
const ELEVENLABS_TIMEOUT_MS = 12_000;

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
    latestVersionCode: 8,
    latestVersionName: "1.7",
    updateTitle: "Prof. NEET v1.7 Security Update Available",
    updateMessage: "Tightened security (Google Email Sign-In required), mandatory Name/Phone/Address verification, and Admin Block/Delete controls. Tap Download APK to update.",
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

export const CLOUDFLARE_WORKERS_SECRETS_URL =
  "https://dash.cloudflare.com/?to=/:account/workers-and-pages";

export const PROVIDER_API_KEY_META = {
  gemini_firebase: {
    secret: "Firebase App Check",
    apiKeyUrl: "https://console.firebase.google.com/project/gen-lang-client-0843910767/genai",
  },
  groq: {
    secret: "GROQ_API_KEY",
    apiKeyUrl: "https://console.groq.com/keys",
  },
  openrouter: {
    secret: "OPENROUTER_API_KEY",
    apiKeyUrl: "https://openrouter.ai/settings/keys",
  },
  gemini: {
    secret: "GEMINI_API_KEY",
    apiKeyUrl: "https://aistudio.google.com/apikey",
  },
  cerebras: {
    secret: "CEREBRAS_API_KEY",
    apiKeyUrl: "https://cloud.cerebras.ai/",
  },
  github: {
    secret: "GITHUB_MODELS_TOKEN",
    apiKeyUrl: "https://github.com/settings/tokens",
  },
  mistral: {
    secret: "MISTRAL_API_KEY",
    apiKeyUrl: "https://console.mistral.ai/api-keys",
  },
  nvidia: {
    secret: "NVIDIA_API_KEY",
    apiKeyUrl: "https://build.nvidia.com/explore/discover",
  },
  cohere: {
    secret: "COHERE_API_KEY",
    apiKeyUrl: "https://dashboard.cohere.com/api-keys",
  },
  huggingface: {
    secret: "HF_TOKEN",
    apiKeyUrl: "https://huggingface.co/settings/tokens",
  },
  sambanova: {
    secret: "SAMBANOVA_API_KEY",
    apiKeyUrl: "https://cloud.sambanova.ai/apis",
  },
  siliconflow: {
    secret: "SILICONFLOW_API_KEY",
    apiKeyUrl: "https://cloud.siliconflow.com/account/ak",
  },
  zhipu: {
    secret: "ZHIPU_API_KEY",
    apiKeyUrl: "https://open.bigmodel.cn/usercenter/apikeys",
  },
  pollinations: {
    secret: "ENABLE_POLLINATIONS (No key needed)",
    apiKeyUrl: "https://text.pollinations.ai/",
  },
  elevenlabs: {
    secret: "ELEVENLABS_API_KEY",
    apiKeyUrl: "https://elevenlabs.io/app/settings/api-keys",
  },
  workers_ai: {
    secret: "Cloudflare env.AI",
    apiKeyUrl: "https://dash.cloudflare.com/?to=/:account/workers-and-pages",
  },
};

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
  "huggingface:meta-llama/Llama-3.3-70B-Instruct": {
    provider: "huggingface",
    model: "meta-llama/Llama-3.3-70B-Instruct",
    displayName: "Hugging Face Llama 3.3 70B (Free)",
    capability: "Open-Source Tutoring & NCERT",
    dailyFreeLimit: 150,
    rpmLimit: 15,
    tpmLimit: 0,
    resetHint: "Monthly free Inference credit",
    whenPaidStarts: "Only if paid PRO enabled on HF account",
  },
  "sambanova:Meta-Llama-3.3-70B-Instruct": {
    provider: "sambanova",
    model: "Meta-Llama-3.3-70B-Instruct",
    displayName: "SambaNova Llama 3.3 70B (Free Fast)",
    capability: "Ultra-fast RDU Physics/Bio",
    dailyFreeLimit: 100,
    rpmLimit: 20,
    tpmLimit: 0,
    resetHint: "Resets daily",
    whenPaidStarts: "After free tier RPD limit",
  },
  "sambanova:DeepSeek-R1-Distill-Llama-70B": {
    provider: "sambanova",
    model: "DeepSeek-R1-Distill-Llama-70B",
    displayName: "SambaNova DeepSeek R1 70B (Free)",
    capability: "Deep Physics Numericals",
    dailyFreeLimit: 100,
    rpmLimit: 10,
    tpmLimit: 0,
    resetHint: "Resets daily",
    whenPaidStarts: "After free tier RPD limit",
  },
  "siliconflow:Qwen/Qwen2.5-7B-Instruct": {
    provider: "siliconflow",
    model: "Qwen/Qwen2.5-7B-Instruct",
    displayName: "SiliconFlow Qwen 2.5 7B (Free)",
    capability: "Hindi, Bio & Fast MCQs",
    dailyFreeLimit: 500,
    rpmLimit: 30,
    tpmLimit: 0,
    resetHint: "Free tier RPM-capped",
    whenPaidStarts: "Only if switching to larger paid models",
  },
  "zhipu:glm-4-flash": {
    provider: "zhipu",
    model: "glm-4-flash",
    displayName: "Zhipu GLM-4 Flash (Always FREE)",
    capability: "Permanent Free Text Backup",
    dailyFreeLimit: 500,
    rpmLimit: 20,
    tpmLimit: 0,
    resetHint: "Permanently free tier",
    whenPaidStarts: "Never — glm-4-flash is permanently ₹0",
  },
  "pollinations:openai": {
    provider: "pollinations",
    model: "openai",
    displayName: "Pollinations AI Open (No Key Needed)",
    capability: "Zero-Key Free Emergency Fallback",
    dailyFreeLimit: 200,
    rpmLimit: 10,
    tpmLimit: 0,
    resetHint: "Community free rate-limit",
    whenPaidStarts: "₹0 forever (enable via ENABLE_POLLINATIONS=true)",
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
    disabledProviders: [], // Master provider IDs paused by Admin (e.g. "mistral", "huggingface")
    elevenLabsEnabled: true,
    elevenLabsMonthlyCharLimit: ELEVENLABS_FREE_MONTHLY_CHARS,
    elevenLabsVoiceId: ELEVENLABS_DEFAULT_VOICE_ID,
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
  const {
    jsonResponse,
    readBodyLimited,
    verifyFirebaseAdmin,
    verifyFirebaseUser,
    isUserBlocked,
    recordAdminAlert,
    autoResolveAdminAlerts,
  } = helpers;

  if (request.method === "GET" && path === "/app/config") {
    return handlePublicAppConfig(env, jsonResponse);
  }

  if (request.method === "GET" && path === "/ai/models") {
    return handlePublicAiModels(env, jsonResponse);
  }

  if (request.method === "POST" && path === "/ai/tts") {
    return handleElevenLabsTts(
      request,
      env,
      ctx,
      jsonResponse,
      readBodyLimited,
      recordAdminAlert,
      autoResolveAdminAlerts
    );
  }

  if (request.method === "POST" && path === "/ai/route") {
    return handleRouteRequest(
      request,
      env,
      ctx,
      jsonResponse,
      readBodyLimited,
      recordAdminAlert,
      autoResolveAdminAlerts,
      isUserBlocked,
      verifyFirebaseUser
    );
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
      return handleAdminAiTest(
        request,
        env,
        ctx,
        jsonResponse,
        readBodyLimited,
        autoResolveAdminAlerts
      );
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

function isProviderMasterEnabled(config, providerId) {
  const id = String(providerId || "").toLowerCase();
  if (!id || id === "gemini_firebase") return true;
  const disabledProviders = new Set(
    Array.isArray(config?.disabledProviders)
      ? config.disabledProviders.map((x) => String(x || "").toLowerCase())
      : []
  );
  if (disabledProviders.has(id)) return false;
  if (id === "groq") return config?.groqEnabled !== false;
  if (id === "openrouter") return config?.openRouterEnabled !== false;
  if (id === "elevenlabs") return config?.elevenLabsEnabled !== false;
  return true;
}

function selectModelChain(taskType, config, hasImage) {
  const chain = [];
  if (hasImage || taskType === "VISION") {
    if (isProviderMasterEnabled(config, "openrouter")) {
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
      const orPrimary = safeOpenRouterModel(config.openRouterTextModel);
      chain.push({ provider: "openrouter", model: orPrimary, capability: "auto_free" });
      chain.push({ provider: "openrouter", model: "meta-llama/llama-3.3-70b-instruct:free", capability: "auto_free" });
      chain.push({ provider: "openrouter", model: "google/gemma-3-27b-it:free", capability: "auto_free" });
    }
  } else if (taskType === "PHYSICS_NUMERICAL") {
    if (config.groqEnabled) {
      chain.push({ provider: "groq", model: config.groqReasoningModel, capability: "reasoning" });
      chain.push({ provider: "groq", model: config.groqGeneralModel, capability: "general" });
    }
    if (config.openRouterEnabled) {
      const orPrimary = safeOpenRouterModel(config.openRouterTextModel);
      chain.push({ provider: "openrouter", model: orPrimary, capability: "auto_free" });
      chain.push({ provider: "openrouter", model: "meta-llama/llama-3.3-70b-instruct:free", capability: "auto_free" });
      chain.push({ provider: "openrouter", model: "google/gemma-3-27b-it:free", capability: "auto_free" });
    }
  } else if (taskType === "CHEMISTRY_REACTION" || taskType === "BIOLOGY_NCERT") {
    if (config.groqEnabled) {
      chain.push({ provider: "groq", model: config.groqGeneralModel, capability: "ncert" });
      chain.push({ provider: "groq", model: config.groqReasoningModel, capability: "reasoning" });
    }
    if (config.openRouterEnabled) {
      const orPrimary = safeOpenRouterModel(config.openRouterTextModel);
      chain.push({ provider: "openrouter", model: orPrimary, capability: "auto_free" });
      chain.push({ provider: "openrouter", model: "google/gemma-3-27b-it:free", capability: "auto_free" });
      chain.push({ provider: "openrouter", model: "meta-llama/llama-3.3-70b-instruct:free", capability: "auto_free" });
    }
  } else if (taskType === "VIRTUAL_LAB") {
    chain.push({ provider: "gemini", model: "gemini-2.5-flash", capability: "lab" });
    if (config.groqEnabled) {
      chain.push({ provider: "groq", model: config.groqReasoningModel, capability: "reasoning" });
      chain.push({ provider: "groq", model: "llama-3.3-70b-versatile", capability: "general" });
    }
    if (config.openRouterEnabled) {
      const orPrimary = safeOpenRouterModel(config.openRouterTextModel);
      chain.push({ provider: "openrouter", model: orPrimary, capability: "auto_free" });
      chain.push({ provider: "openrouter", model: "google/gemma-3-27b-it:free", capability: "auto_free" });
      chain.push({ provider: "openrouter", model: "meta-llama/llama-3.3-70b-instruct:free", capability: "auto_free" });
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
    chain.push({ provider: "sambanova", model: "Meta-Llama-3.3-70B-Instruct", capability: "free_api" });
    chain.push({ provider: "huggingface", model: "meta-llama/Llama-3.3-70B-Instruct", capability: "free_api" });
    chain.push({ provider: "siliconflow", model: "Qwen/Qwen2.5-7B-Instruct", capability: "free_api" });
    chain.push({ provider: "zhipu", model: "glm-4-flash", capability: "free_api" });
    chain.push({ provider: "pollinations", model: "openai", capability: "auto_free" });
    if (config.openRouterEnabled) {
      const orPrimary = safeOpenRouterModel(config.openRouterTextModel);
      chain.push({ provider: "openrouter", model: orPrimary, capability: "auto_free" });
      chain.push({ provider: "openrouter", model: "meta-llama/llama-3.3-70b-instruct:free", capability: "auto_free" });
      chain.push({ provider: "openrouter", model: "google/gemma-3-27b-it:free", capability: "auto_free" });
    }
  }

  // Deduplicate exact provider+model pairs and skip any model or provider paused by Admin
  const disabledSet = new Set(Array.isArray(config.disabledModels) ? config.disabledModels : []);
  const seen = new Set();
  return chain.filter((item) => {
    const key = `${item.provider}:${item.model}`;
    if (!isProviderMasterEnabled(config, item.provider) || disabledSet.has(key) || seen.has(key)) return false;
    seen.add(key);
    return true;
  });
}

function safeOpenRouterModel(modelId) {
  return isAllowedFreeOpenRouterModel(modelId) ? modelId.trim() : "openrouter/free";
}

async function handleRouteRequest(
  request,
  env,
  ctx,
  jsonResponse,
  readBodyLimited,
  recordAdminAlert,
  autoResolveAdminAlerts,
  isUserBlocked,
  verifyFirebaseUser
) {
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
  const preferredProvider = String(body?.preferredProvider || "").trim().toLowerCase();
  const preferredModel = String(body?.preferredModel || "").trim();
  const testOnly = body?.testOnly === true;
  const strictModel = body?.strictModel === true || testOnly;

  if (!prompt || prompt.length > MAX_PROMPT_CHARS) {
    return jsonResponse({ ok: false, error: "Prompt must be between 1 and 8000 characters." }, 400);
  }
  if (BLOCKED_INPUT_RE.test(prompt)) {
    return jsonResponse({ ok: false, error: "Prompt blocked by safety filter." }, 400);
  }

  let effectiveEmail = userEmail;
  if (typeof verifyFirebaseUser === "function" && (request.headers.get("Authorization") || "").startsWith("Bearer ")) {
    const authRes = await verifyFirebaseUser(request);
    if (!authRes.ok) {
      return jsonResponse({ ok: false, error: authRes.error }, authRes.status);
    }
    effectiveEmail = authRes.email;
  }

  if (typeof isUserBlocked === "function" && effectiveEmail) {
    const blockCheck = await isUserBlocked(env, { email: effectiveEmail });
    if (blockCheck.blocked) {
      return jsonResponse(
        { ok: false, blocked: true, error: blockCheck.reason || "Account blocked by administrator." },
        403
      );
    }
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

  // Response cache lookup (skip for images, manual tests, preferred single-model checks, or cross-checks)
  const cacheHash = !hasImage && config.cacheEnabled && !wantCrossCheck && !testOnly && !preferredProvider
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
  let chain = selectModelChain(taskType, config, hasImage);

  // Honor student's manual model selection (while keeping free-only lock & Admin pauses enforced)
  if (preferredProvider && preferredModel && preferredProvider !== "auto") {
    const prefKey = `${preferredProvider}:${preferredModel}`;
    const disabledSet = new Set(Array.isArray(config.disabledModels) ? config.disabledModels : []);
    const providerPaused = !isProviderMasterEnabled(config, preferredProvider);
    const isOpenRouterPaid =
      preferredProvider === "openrouter" && !isAllowedFreeOpenRouterModel(preferredModel);

    if (isOpenRouterPaid) {
      return jsonResponse(
        {
          ok: false,
          blockedPaidModel: true,
          userMessage: "Only free models are allowed (Free-Only Lock ON).",
          estimatedCostInr: 0,
        },
        400
      );
    }
    if (providerPaused || disabledSet.has(prefKey)) {
      if (strictModel) {
        return jsonResponse(
          {
            ok: false,
            pausedByAdmin: true,
            userMessage: "This AI model is paused by Admin right now. Please select another model or Auto.",
            estimatedCostInr: 0,
          },
          200
        );
      }
    } else if (getProviderEndpoint(preferredProvider)) {
      const preferredCandidate = {
        provider: preferredProvider,
        model: preferredModel,
        capability: testOnly ? "fast" : "selected",
      };
      if (strictModel) {
        chain = [preferredCandidate];
      } else {
        chain = [
          preferredCandidate,
          ...chain.filter((c) => `${c.provider}:${c.model}` !== prefKey),
        ];
      }
    } else if (strictModel) {
      return jsonResponse(
        {
          ok: false,
          userMessage: `Provider '${preferredProvider}' is not supported on the server router.`,
          estimatedCostInr: 0,
        },
        200
      );
    }
  }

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
      maxTokensOverride: testOnly ? 80 : 0,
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

    const lastAttempt = attempts[0] || null;
    const isSingleModelFailure = strictModel && preferredProvider && preferredModel;
    return jsonResponse(
      {
        ok: false,
        allFreeExhausted: !isSingleModelFailure,
        fallbackToClientGemini: !isSingleModelFailure,
        attemptsCount: attempts.length,
        userMessage: isSingleModelFailure
          ? lastAttempt?.skipped
            ? `${preferredProvider}/${preferredModel}: ${lastAttempt.reason}`
            : `${preferredProvider}/${preferredModel} failed: ${lastAttempt?.error || "Unavailable right now"}`
          : anyConfigured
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
  delete cooldowns[`${winner.provider}:${winner.model}`];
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

  if (effectiveEmail && env?.SUBSCRIPTIONS) {
    scheduleSave(
      ctx,
      recordUserActiveAiModel(env.SUBSCRIPTIONS, effectiveEmail, `${winner.provider}:${winner.model}`, winner.model, now)
    );
  }

  if (typeof autoResolveAdminAlerts === "function") {
    scheduleSave(
      ctx,
      autoResolveAdminAlerts(
        env,
        ["multi-ai router", `${winner.provider}:${winner.model}`, winner.provider],
        `Auto-resolved: ${winner.provider} (${winner.model}) answered live in ${winner.latencyMs}ms.`,
        { skipFeaturePrefixes: ["model free limit"] }
      )
    );
  }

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

async function invokeFreeProvider({
  candidate,
  env,
  prompt,
  systemPrompt,
  language,
  imageBase64,
  requireJson,
  maxTokensOverride = 0,
}) {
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
  const isKeyless = candidate.provider === "pollinations" && Boolean(env?.ENABLE_POLLINATIONS === "true");
  if (!endpoint || (!apiKey && !isKeyless)) {
    return { ok: false, status: 400, error: `Provider '${candidate.provider}' not configured.`, latencyMs: 0, cooldownMs: 0 };
  }
  const headers = {
    ...(apiKey && apiKey !== "keyless-free" ? { Authorization: `Bearer ${apiKey}` } : {}),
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
    max_tokens: maxTokensOverride > 0 ? maxTokensOverride : candidate.capability === "fast" ? 900 : 1400,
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
      const rawErrText = await res.text();
      const formattedErr = formatProviderHttpError(res.status, rawErrText);
      const retryAfterSec = Number(res.headers.get("Retry-After") || 0);
      let cooldownMs = 0;
      if (res.status === 429) {
        const isDaily = /day|daily|rpd|quota|tpd/i.test(rawErrText);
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
      return { ok: false, status: res.status, error: formattedErr, latencyMs, cooldownMs };
    }

    const data = await res.json();
    const choice = data?.choices?.[0];
    const content = choice?.message?.content;
    const text = typeof content === "string" ? content.trim() : "";
    if (!text) {
      const hasReasoning = Boolean(choice?.message?.reasoning || choice?.message?.reasoning_content);
      const finishReason = String(choice?.finish_reason || "");
      const detail =
        hasReasoning || finishReason === "length"
          ? "Reasoning model exhausted token limit before final answer — try backup :free model."
          : "Empty response from provider";
      return { ok: false, status: 502, error: detail, latencyMs, cooldownMs: 0 };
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

function taskSuggestionForSpec(key, spec) {
  const k = String(key || "").toLowerCase();
  const cap = String(spec?.capability || "").toLowerCase();
  if (k.includes("gpt-oss-120b") || k.includes("deepseek-r1")) {
    return { bestFor: "Physics Numericals", taskHint: "Best for step-by-step formulas, derivations & hard traps" };
  }
  if (k.includes("nemotron-3.5-super-vl") || k.includes("llama-4-scout") || cap.includes("vision") || cap.includes("photo")) {
    return { bestFor: "Photos & Diagrams", taskHint: "Best for reading question photos, NCERT pages & diagrams" };
  }
  if (k.includes("gemini-2.5-pro") || k.includes("nemotron-3-ultra")) {
    return { bestFor: "Deep Concepts & 3D Lab", taskHint: "Best for deep NCERT explanations & tough NEET concepts" };
  }
  if (k.includes("gemini-2.5-flash")) {
    return { bestFor: "All-Round + Virtual Lab", taskHint: "Best balanced pick for doubts, NCERT Hindi & 3D Virtual Lab" };
  }
  if (k.includes("qwen") || k.includes("gemma") || k.includes("mistral")) {
    return { bestFor: "Hindi & Chemistry", taskHint: "Best for Chemistry reactions, Biology NCERT & Hindi/Hinglish" };
  }
  if (k.includes("gpt-oss-20b") || k.includes("lightning") || k.includes("cerebras")) {
    return { bestFor: "Instant Fast Doubts", taskHint: "Fastest replies for short MCQs, definitions & quick revision" };
  }
  if (k.includes("cohere")) {
    return { bestFor: "NCERT Grounding", taskHint: "Great for structured NCERT revision summaries & RAG" };
  }
  if (k.includes("openrouter/free")) {
    return { bestFor: "Auto Free Backup", taskHint: "Automatically picks whichever :free model is online & fastest" };
  }
  return { bestFor: "General NEET Study", taskHint: spec?.capability || "Balanced tutoring & NCERT Q&A" };
}

function monthKeyNow() {
  return dayKeyNow().slice(0, 7);
}

async function loadElevenLabsQuota(kv) {
  const month = monthKeyNow();
  const base = { month, usedChars: 0, requests: 0, lastError: "", updatedAtMs: 0 };
  if (!kv) return base;
  const stored = (await kv.get(AI_ELEVENLABS_QUOTA_KEY, "json")) || {};
  if (stored.month !== month) return base;
  return {
    month,
    usedChars: Math.max(0, Number(stored.usedChars || 0)),
    requests: Math.max(0, Number(stored.requests || 0)),
    lastError: String(stored.lastError || ""),
    updatedAtMs: Number(stored.updatedAtMs || 0),
  };
}

function buildElevenLabsStatus(env, config, elQuota) {
  const configured = Boolean(env && env.ELEVENLABS_API_KEY);
  const enabled = config.elevenLabsEnabled !== false;
  const limitRaw = Number(config.elevenLabsMonthlyCharLimit);
  const monthlyCharLimit = Number.isFinite(limitRaw)
    ? Math.max(0, Math.min(ELEVENLABS_FREE_MONTHLY_CHARS, Math.round(limitRaw)))
    : ELEVENLABS_FREE_MONTHLY_CHARS;
  const usedMonthChars = Math.max(0, Number(elQuota.usedChars || 0));
  const remainingChars = Math.max(0, monthlyCharLimit - usedMonthChars);
  const percentUsed =
    monthlyCharLimit > 0 ? Math.min(100, Math.round((usedMonthChars * 100) / monthlyCharLimit)) : 100;
  const alertThreshold = Number(config.budgetAlertPercent || 80);

  let levelStatus = "OK";
  let statusLabel = "ACTIVE (FREE)";
  if (!configured) {
    levelStatus = "NEEDS_KEY";
    statusLabel = "NEEDS ELEVENLABS_API_KEY";
  } else if (!enabled) {
    levelStatus = "PAUSED";
    statusLabel = "PAUSED BY ADMIN";
  } else if (remainingChars <= 0 || monthlyCharLimit === 0) {
    levelStatus = "EXHAUSTED";
    statusLabel = "FREE LIMIT HIT (DEVICE TTS)";
  } else if (percentUsed >= alertThreshold) {
    levelStatus = "NEAR_LIMIT";
    statusLabel = "NEAR FREE LIMIT";
  }

  return {
    configured,
    enabled,
    voiceId: String(config.elevenLabsVoiceId || ELEVENLABS_DEFAULT_VOICE_ID),
    usedMonthChars,
    monthlyCharLimit,
    remainingChars,
    percentUsed,
    requests: Number(elQuota.requests || 0),
    lastError: String(elQuota.lastError || ""),
    levelStatus,
    statusLabel,
    bestFor: "Studio Hindi Voice",
    taskHint: "Natural professor voice strictly capped at 10,000 free chars/month; falls back to free Android TTS.",
    whenPaidStarts: "Locked FREE: auto-stops at 10,000 chars/month so ₹0 is ever billed.",
  };
}

async function handlePublicAiModels(env, jsonResponse) {
  const kv = env && env.SUBSCRIPTIONS;
  const [config, stats, cooldowns, elQuota] = await Promise.all([
    kv ? loadConfig(kv) : defaultConfig(),
    kv ? loadStats(kv) : defaultStats(),
    kv ? loadCooldowns(kv) : {},
    loadElevenLabsQuota(kv),
  ]);
  const now = Date.now();
  const today = dayKeyNow();
  const disabledSet = new Set(Array.isArray(config.disabledModels) ? config.disabledModels : []);

  const models = Object.entries(MODEL_QUOTA_SPECS).map(([key, spec]) => {
    const rawStat = (stats.models && stats.models[key]) || {};
    const usedToday = rawStat.day === today ? Number(rawStat.dayCount || 0) : 0;
    const remainingToday = Math.max(0, spec.dailyFreeLimit - usedToday);
    const configured = Boolean(getProviderApiKey(env, spec.provider));
    const providerEnabled = isProviderMasterEnabled(config, spec.provider);
    const enabled = providerEnabled && !disabledSet.has(key);
    const inCooldown = Number(cooldowns[key] || 0) > now;
    const hint = taskSuggestionForSpec(key, spec);

    let statusLabel = "READY";
    if (!configured) statusLabel = "NEEDS KEY";
    else if (!enabled) statusLabel = "PAUSED";
    else if (inCooldown || remainingToday <= 0) statusLabel = "LIMIT WAIT";

    return {
      id: key,
      provider: spec.provider,
      model: spec.model,
      displayName: spec.displayName,
      bestFor: hint.bestFor,
      taskHint: hint.taskHint,
      configured,
      enabled,
      inCooldown,
      remainingToday,
      dailyFreeLimit: spec.dailyFreeLimit,
      statusLabel,
    };
  });

  const elStatus = buildElevenLabsStatus(env, config, elQuota);
  return jsonResponse(
    {
      ok: true,
      freeOnlyLock: true,
      models,
      elevenLabs: {
        configured: elStatus.configured,
        enabled: elStatus.enabled,
        remainingChars: elStatus.remainingChars,
        monthlyCharLimit: elStatus.monthlyCharLimit,
        statusLabel: elStatus.statusLabel,
        bestFor: elStatus.bestFor,
      },
    },
    200
  );
}

async function handleElevenLabsTts(
  request,
  env,
  ctx,
  jsonResponse,
  readBodyLimited,
  recordAdminAlert,
  autoResolveAdminAlerts
) {
  if (!env || !env.SUBSCRIPTIONS) {
    return jsonResponse({ ok: false, fallbackToDeviceTts: true, reason: "Storage unavailable. Using device voice." }, 200);
  }
  const raw = await readBodyLimited(request, 8192);
  if (raw === null) {
    return jsonResponse({ ok: false, fallbackToDeviceTts: true, reason: "Voice text too long." }, 413);
  }
  let body;
  try {
    body = JSON.parse(raw);
  } catch {
    return jsonResponse({ ok: false, fallbackToDeviceTts: true, reason: "Invalid JSON." }, 400);
  }

  const text = String(body?.text || "").replace(/\s+/g, " ").trim().slice(0, ELEVENLABS_MAX_CHARS_PER_REQ);
  if (!text) {
    return jsonResponse({ ok: false, fallbackToDeviceTts: true, reason: "Empty text." }, 400);
  }

  const [config, elQuota] = await Promise.all([
    loadConfig(env.SUBSCRIPTIONS),
    loadElevenLabsQuota(env.SUBSCRIPTIONS),
  ]);
  const status = buildElevenLabsStatus(env, config, elQuota);

  if (!status.enabled) {
    return jsonResponse(
      {
        ok: false,
        fallbackToDeviceTts: true,
        pausedByAdmin: true,
        reason: "ElevenLabs voice is turned OFF by Admin. Using free device voice.",
        usedMonthChars: status.usedMonthChars,
        monthlyCharLimit: status.monthlyCharLimit,
        remainingChars: status.remainingChars,
      },
      200
    );
  }
  if (!status.configured) {
    return jsonResponse(
      {
        ok: false,
        fallbackToDeviceTts: true,
        needsKey: true,
        reason: "ELEVENLABS_API_KEY not added in Cloudflare Worker Secrets yet. Using free device voice.",
        usedMonthChars: status.usedMonthChars,
        monthlyCharLimit: status.monthlyCharLimit,
        remainingChars: status.remainingChars,
      },
      200
    );
  }
  if (status.usedMonthChars + text.length > status.monthlyCharLimit) {
    if (typeof recordAdminAlert === "function") {
      scheduleSave(
        ctx,
        recordAdminAlert(env, ctx, {
          feature: "ElevenLabs Voice",
          severity: "WARNING",
          message: `ElevenLabs free monthly cap reached (${status.usedMonthChars}/${status.monthlyCharLimit} chars). Auto-switched students to free Android TTS.`,
        })
      );
    }
    return jsonResponse(
      {
        ok: false,
        fallbackToDeviceTts: true,
        limitHit: true,
        reason: `Free monthly ElevenLabs limit (${status.monthlyCharLimit} chars) reached. Switched to free device voice.`,
        usedMonthChars: status.usedMonthChars,
        monthlyCharLimit: status.monthlyCharLimit,
        remainingChars: status.remainingChars,
      },
      200
    );
  }

  const voiceId = /^[A-Za-z0-9]{8,40}$/.test(status.voiceId) ? status.voiceId : ELEVENLABS_DEFAULT_VOICE_ID;
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), ELEVENLABS_TIMEOUT_MS);

  try {
    const res = await fetch(`${ELEVENLABS_TTS_ENDPOINT}${voiceId}`, {
      method: "POST",
      headers: {
        "xi-api-key": env.ELEVENLABS_API_KEY,
        "Content-Type": "application/json",
        Accept: "audio/mpeg",
      },
      body: JSON.stringify({
        text,
        model_id: "eleven_multilingual_v2",
        voice_settings: { stability: 0.45, similarity_boost: 0.72 },
      }),
      signal: controller.signal,
    });

    if (!res.ok) {
      const errText = (await res.text()).slice(0, 220);
      const nextQuota = {
        ...elQuota,
        lastError: `HTTP ${res.status}: ${errText}`,
        updatedAtMs: Date.now(),
      };
      scheduleSave(
        ctx,
        env.SUBSCRIPTIONS.put(AI_ELEVENLABS_QUOTA_KEY, JSON.stringify(nextQuota), { expirationTtl: QUOTA_TTL_SECONDS })
      );
      if ((res.status === 401 || res.status === 402 || res.status === 429) && typeof recordAdminAlert === "function") {
        scheduleSave(
          ctx,
          recordAdminAlert(env, ctx, {
            feature: "ElevenLabs Voice",
            severity: res.status === 401 ? "ERROR" : "WARNING",
            message: `ElevenLabs returned HTTP ${res.status}. Switched to free device voice. ${errText.slice(0, 120)}`,
          })
        );
      }
      return jsonResponse(
        {
          ok: false,
          fallbackToDeviceTts: true,
          reason: `ElevenLabs unavailable (HTTP ${res.status}). Using free device voice.`,
        },
        200
      );
    }

    const audioBytes = await res.arrayBuffer();
    const updatedUsed = elQuota.usedChars + text.length;
    const nextQuota = {
      month: monthKeyNow(),
      usedChars: updatedUsed,
      requests: elQuota.requests + 1,
      lastError: "",
      updatedAtMs: Date.now(),
    };
    await env.SUBSCRIPTIONS.put(AI_ELEVENLABS_QUOTA_KEY, JSON.stringify(nextQuota), {
      expirationTtl: QUOTA_TTL_SECONDS,
    });

    if (typeof autoResolveAdminAlerts === "function") {
      scheduleSave(
        ctx,
        autoResolveAdminAlerts(env, ["elevenlabs"], "Auto-resolved: ElevenLabs TTS succeeded within free tier.")
      );
    }

    return new Response(audioBytes, {
      status: 200,
      headers: {
        "Content-Type": "audio/mpeg",
        "Cache-Control": "no-store",
        "X-ElevenLabs-Used-Chars": String(updatedUsed),
        "X-ElevenLabs-Remaining-Chars": String(Math.max(0, status.monthlyCharLimit - updatedUsed)),
        "X-ElevenLabs-Monthly-Limit": String(status.monthlyCharLimit),
        "Access-Control-Allow-Origin": "*",
      },
    });
  } catch (err) {
    const msg = err?.name === "AbortError" ? "ElevenLabs timed out" : String(err?.message || "Network error");
    const nextQuota = { ...elQuota, lastError: msg.slice(0, 180), updatedAtMs: Date.now() };
    scheduleSave(
      ctx,
      env.SUBSCRIPTIONS.put(AI_ELEVENLABS_QUOTA_KEY, JSON.stringify(nextQuota), { expirationTtl: QUOTA_TTL_SECONDS })
    );
    return jsonResponse(
      { ok: false, fallbackToDeviceTts: true, reason: `${msg}. Using free device voice.` },
      200
    );
  } finally {
    clearTimeout(timer);
  }
}

function buildAiHealthSummary(env, config, modelQuotas, elStatus) {
  const diagnoses = [
    {
      target: "gemini_firebase",
      displayName: "Gemini (Firebase Client SDK)",
      status: "HEALTHY",
      enabled: true,
      detail: "Primary on-app free tier active via App Check.",
      fix: "",
      apiKeyUrl: PROVIDER_API_KEY_META.gemini_firebase.apiKeyUrl,
      apiSecretName: PROVIDER_API_KEY_META.gemini_firebase.secret,
    },
  ];

  const providerLabels = [
    { id: "groq", name: "Groq Free LPU", secret: "GROQ_API_KEY" },
    { id: "openrouter", name: "OpenRouter (:free)", secret: "OPENROUTER_API_KEY" },
    { id: "gemini", name: "Gemini REST API", secret: "GEMINI_API_KEY" },
    { id: "cerebras", name: "Cerebras Free", secret: "CEREBRAS_API_KEY" },
    { id: "github", name: "GitHub Models", secret: "GITHUB_MODELS_TOKEN" },
    { id: "mistral", name: "Mistral Experiment", secret: "MISTRAL_API_KEY" },
    { id: "nvidia", name: "NVIDIA NIM Trial", secret: "NVIDIA_API_KEY" },
    { id: "cohere", name: "Cohere Trial", secret: "COHERE_API_KEY" },
    { id: "huggingface", name: "Hugging Face Free", secret: "HF_TOKEN" },
    { id: "sambanova", name: "SambaNova Free", secret: "SAMBANOVA_API_KEY" },
    { id: "siliconflow", name: "SiliconFlow Free", secret: "SILICONFLOW_API_KEY" },
    { id: "zhipu", name: "Zhipu GLM-4 Flash (Free)", secret: "ZHIPU_API_KEY" },
    { id: "pollinations", name: "Pollinations AI (Keyless Free)", secret: "ENABLE_POLLINATIONS" },
  ];

  for (const p of providerLabels) {
    const pModels = modelQuotas.filter((m) => m.provider === p.id);
    const activeModels = pModels.filter((m) => m.enabled);
    const hasKey = Boolean(getProviderApiKey(env, p.id));
    const masterEnabled = isProviderMasterEnabled(config, p.id);
    const anyCooldown = activeModels.some((m) => m.inCooldown);
    const anyLimitHit = activeModels.some((m) => m.percentUsed >= 100);
    const anyErr = activeModels.find((m) => m.lastError);
    const anyEnabled = activeModels.length > 0;
    const meta = PROVIDER_API_KEY_META[p.id] || {};

    if (!masterEnabled) {
      diagnoses.push({
        target: p.id,
        displayName: p.name,
        status: "PAUSED",
        enabled: false,
        detail: "Manually turned OFF in Admin AI Center.",
        fix: "Switch ON whenever you want students to use this provider again.",
        apiKeyUrl: meta.apiKeyUrl || "",
        apiSecretName: p.secret,
      });
    } else if (!hasKey) {
      diagnoses.push({
        target: p.id,
        displayName: p.name,
        status: "NEEDS_KEY",
        enabled: true,
        detail: `Secret ${p.secret} not configured in Cloudflare Workers.`,
        fix: `Tap 'Get Key' -> generate key -> add ${p.secret} in Cloudflare Worker Secrets.`,
        apiKeyUrl: meta.apiKeyUrl || "",
        apiSecretName: p.secret,
      });
    } else if (!anyEnabled) {
      diagnoses.push({
        target: p.id,
        displayName: p.name,
        status: "PAUSED",
        enabled: false,
        detail: "All models under this provider are paused manually.",
        fix: "Toggle ON the provider switch or any model below.",
        apiKeyUrl: meta.apiKeyUrl || "",
        apiSecretName: p.secret,
      });
    } else if (anyLimitHit) {
      diagnoses.push({
        target: p.id,
        displayName: p.name,
        status: "LIMIT_HIT",
        enabled: true,
        detail: "One or more models reached daily free limit.",
        fix: "Wait for UTC daily reset or switch primary model.",
        apiKeyUrl: meta.apiKeyUrl || "",
        apiSecretName: p.secret,
      });
    } else if (anyCooldown) {
      diagnoses.push({
        target: p.id,
        displayName: p.name,
        status: "COOLDOWN",
        enabled: true,
        detail: anyErr ? `Rate-limited: ${cleanStoredErrorMessage(anyErr.lastError).slice(0, 140)}` : "Temporary cooldown after 429/error.",
        fix: "Tap 'Check All AI' after reset to verify & auto-clear alert.",
        apiKeyUrl: meta.apiKeyUrl || "",
        apiSecretName: p.secret,
      });
    } else if (anyErr && anyErr.lastError) {
      const cleanErr = cleanStoredErrorMessage(anyErr.lastError);
      let fixMsg = "Tap 'Test' to re-check or verify API key validity in Cloudflare.";
      if (p.id === "openrouter") {
        if (/401|403|invalid api key|unauthorized|user not found/i.test(cleanErr)) {
          fixMsg = "OPENROUTER_API_KEY invalid/expired hai — 'Get API Key' se nayi key banakar Cloudflare Secrets me update karein.";
        } else if (/404|data policy|privacy|no endpoints|provider returned/i.test(cleanErr)) {
          fixMsg = "OpenRouter.ai → Settings → Privacy me 'Enable free endpoints' ON karein, ya backup :free model use karke 'Test' dabaye.";
        } else if (/empty|token limit|reasoning|length/i.test(cleanErr)) {
          fixMsg = "Thinking model ne reply limit bhar di thi — ab ping limit badha di hai; 'Test' dubara dabaye.";
        } else if (/429|rate|quota/i.test(cleanErr)) {
          fixMsg = "Free rate limit hit hui thi (50 RPD / 20 RPM) — kuch der baad ya UTC reset par 'Test' dabaye.";
        } else if (/timeout|504/i.test(cleanErr)) {
          fixMsg = "OpenRouter slow respond kar raha tha — 'Test' dubara dabaye ya dusra free provider ON rakhein.";
        }
      }
      diagnoses.push({
        target: p.id,
        displayName: p.name,
        status: "ERROR",
        enabled: true,
        detail: cleanErr.slice(0, 220),
        fix: fixMsg,
        apiKeyUrl: meta.apiKeyUrl || "",
        apiSecretName: p.secret,
      });
    } else {
      const totalLeft = activeModels.reduce((sum, m) => sum + Number(m.remainingToday || 0), 0);
      diagnoses.push({
        target: p.id,
        displayName: p.name,
        status: "HEALTHY",
        enabled: true,
        detail: `Active & ready • ${totalLeft} free req left today across ${activeModels.length} model(s).`,
        fix: "",
        apiKeyUrl: meta.apiKeyUrl || "",
        apiSecretName: p.secret,
      });
    }
  }

  // ElevenLabs Free Voice entry
  diagnoses.push({
    target: "elevenlabs",
    displayName: "ElevenLabs Free Voice",
    status: elStatus.levelStatus === "OK" ? "HEALTHY" : elStatus.levelStatus === "EXHAUSTED" ? "LIMIT_HIT" : elStatus.levelStatus === "NEAR_LIMIT" ? "HEALTHY" : elStatus.levelStatus,
    enabled: Boolean(elStatus.enabled),
    detail: elStatus.configured
      ? `${elStatus.usedMonthChars}/${elStatus.monthlyCharLimit} chars used • ${elStatus.remainingChars} left this month.`
      : "ELEVENLABS_API_KEY missing (using unlimited free Android TTS).",
    fix: elStatus.configured
      ? elStatus.levelStatus === "EXHAUSTED"
        ? "Monthly free cap hit — waits until next month (₹0 safe)."
        : ""
      : "Tap 'Get Key' -> copy ElevenLabs key -> add ELEVENLABS_API_KEY in Cloudflare Worker Secrets.",
    apiKeyUrl: PROVIDER_API_KEY_META.elevenlabs.apiKeyUrl,
    apiSecretName: PROVIDER_API_KEY_META.elevenlabs.secret,
  });

  const workingCount = diagnoses.filter((d) => d.status === "HEALTHY").length;
  const issueCount = diagnoses.filter((d) => d.status === "ERROR" || d.status === "COOLDOWN" || d.status === "LIMIT_HIT").length;
  const needsKeyCount = diagnoses.filter((d) => d.status === "NEEDS_KEY").length;
  const pausedCount = diagnoses.filter((d) => d.status === "PAUSED").length;
  const overallHealthy = issueCount === 0 && workingCount >= 1;

  const summaryLine = issueCount > 0
    ? `${issueCount} AI service(s) stuck/limited • ${workingCount} working • ${needsKeyCount} optional key(s) missing`
    : `${workingCount} AI service(s) healthy • ${pausedCount} paused • ${needsKeyCount} optional key(s) missing`;

  return {
    overallHealthy,
    workingCount,
    issueCount,
    needsKeyCount,
    pausedCount,
    summaryLine,
    diagnoses,
  };
}

async function handleAdminAiStatus(env, jsonResponse) {
  const [config, stats, cooldowns, elQuota, liveUsers] = await Promise.all([
    loadConfig(env.SUBSCRIPTIONS),
    loadStats(env.SUBSCRIPTIONS),
    loadCooldowns(env.SUBSCRIPTIONS),
    loadElevenLabsQuota(env.SUBSCRIPTIONS),
    loadLiveModelUsersSummary(env.SUBSCRIPTIONS),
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
  const elevenLabs = {
    ...buildElevenLabsStatus(env, config, elQuota),
    apiKeyUrl: PROVIDER_API_KEY_META.elevenlabs.apiKeyUrl,
    apiSecretName: PROVIDER_API_KEY_META.elevenlabs.secret,
  };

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
      apiKeyUrl: PROVIDER_API_KEY_META.gemini_firebase.apiKeyUrl,
      apiSecretName: PROVIDER_API_KEY_META.gemini_firebase.secret,
    },
    {
      ...buildProviderSummary("groq", "Groq API (Free LPU)", groqHasKey, isProviderMasterEnabled(config, "groq"),
        `${config.groqFastModel} / ${config.groqReasoningModel}`,
        "~10 RPM • ~100 RPD/model • ~8K TPM (free tier)",
        stats.providers.groq, activeCooldowns),
      apiKeyUrl: PROVIDER_API_KEY_META.groq.apiKeyUrl,
      apiSecretName: PROVIDER_API_KEY_META.groq.secret,
    },
    {
      ...buildProviderSummary("openrouter", "OpenRouter API (:free Lock)", openRouterHasKey, isProviderMasterEnabled(config, "openrouter"),
        `${config.openRouterTextModel} | Vision: ${config.openRouterVisionModel}`,
        "20 RPM • 50 RPD free (1,000 RPD after $10 top-up)",
        stats.providers.openrouter, activeCooldowns),
      apiKeyUrl: PROVIDER_API_KEY_META.openrouter.apiKeyUrl,
      apiSecretName: PROVIDER_API_KEY_META.openrouter.secret,
    },
    ...[
      { id: "gemini", name: "Gemini REST API", model: "gemini-2.5-flash", limit: "Free tier RPM/RPD via AI Studio key" },
      { id: "cerebras", name: "Cerebras Free", model: "llama-3.3-70b", limit: "Free developer tier daily tokens" },
      { id: "github", name: "GitHub Models", model: "gpt-4o-mini", limit: "Free GitHub token rate limits" },
      { id: "mistral", name: "Mistral Experiment", model: "mistral-small-latest", limit: "Free experiment tier limits" },
      { id: "nvidia", name: "NVIDIA NIM Trial", model: "meta/llama-3.1-70b-instruct", limit: "Free starter NIM credits" },
      { id: "cohere", name: "Cohere Trial", model: "command-a-03-2025", limit: "Free trial API quota" },
      { id: "huggingface", name: "Hugging Face Free", model: "meta-llama/Llama-3.3-70B-Instruct", limit: "Free HF serverless quota" },
      { id: "sambanova", name: "SambaNova Free", model: "Meta-Llama-3.3-70B-Instruct", limit: "Free fast tier RPM/RPD" },
      { id: "siliconflow", name: "SiliconFlow Free", model: "Qwen/Qwen2.5-7B-Instruct", limit: "Free Qwen 7B endpoint" },
      { id: "zhipu", name: "Zhipu GLM-4 Flash", model: "glm-4-flash", limit: "Permanently free tier" },
      { id: "pollinations", name: "Pollinations AI (Keyless)", model: "openai", limit: "Keyless backup (ENABLE_POLLINATIONS=true)" },
    ].map((p) => {
      const meta = PROVIDER_API_KEY_META[p.id] || {};
      return {
        ...buildProviderSummary(p.id, p.name, Boolean(getProviderApiKey(env, p.id)), isProviderMasterEnabled(config, p.id),
          p.model, p.limit, stats.providers[p.id], activeCooldowns),
        apiKeyUrl: meta.apiKeyUrl || "",
        apiSecretName: meta.secret || "",
      };
    }),
    {
      ...buildProviderSummary("workers_ai", "Cloudflare Workers AI (Optional)", workersAiBound, false,
        "Catalog / Free 10K neurons/day",
        "Optional extra free slot via env.AI binding",
        stats.providers.workers_ai, activeCooldowns),
      apiKeyUrl: PROVIDER_API_KEY_META.workers_ai.apiKeyUrl,
      apiSecretName: PROVIDER_API_KEY_META.workers_ai.secret,
    },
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
    const providerEnabled = isProviderMasterEnabled(config, spec.provider);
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

    const hint = taskSuggestionForSpec(key, spec);
    const keyMeta = PROVIDER_API_KEY_META[spec.provider] || {};
    const liveModelCounts = liveUsers.perModelMap.get(key) || { onlineCount: 0, totalUsers: 0 };

    return {
      key,
      provider: spec.provider,
      model: spec.model,
      displayName: spec.displayName,
      capability: spec.capability,
      bestFor: hint.bestFor,
      taskHint: hint.taskHint,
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
      apiKeyUrl: keyMeta.apiKeyUrl || "",
      apiSecretName: keyMeta.secret || "",
      cloudflareSecretsUrl: CLOUDFLARE_WORKERS_SECRETS_URL,
      onlineUsersCount: liveModelCounts.onlineCount,
      activeUsersCount: liveModelCounts.totalUsers,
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

  const healthSummary = buildAiHealthSummary(env, config, modelQuotas, elevenLabs);

  return jsonResponse(
    {
      ok: true,
      freeOnlyLock: true,
      estimatedCostInr: 0,
      monthlyBudgetLimitInr: Number(config.monthlyBudgetLimitInr || 0),
      budgetAlertPercent: alertThreshold,
      cloudflareSecretsUrl: CLOUDFLARE_WORKERS_SECRETS_URL,
      liveUsersSummary: {
        onlineUsersCount: liveUsers.onlineUsersCount,
        totalTrackedUsers: liveUsers.totalTrackedUsers,
        modelBreakdown: liveUsers.modelBreakdown,
      },
      config,
      stats: {
        totalRequests: stats.totalRequests,
        successRequests: stats.successRequests,
        failedRequests: stats.failedRequests,
        cacheHits: stats.cacheHits,
        todayRequests: stats.todayRequests,
        updatedAtMs: stats.updatedAtMs,
      },
      healthSummary,
      elevenLabs,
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
  if (typeof body.elevenLabsEnabled === "boolean") next.elevenLabsEnabled = body.elevenLabsEnabled;
  if (Number.isFinite(body.elevenLabsMonthlyCharLimit)) {
    // Hard free-tier lock: clamp strictly between 0 and 10,000 chars/month
    next.elevenLabsMonthlyCharLimit = Math.max(0, Math.min(ELEVENLABS_FREE_MONTHLY_CHARS, Math.round(body.elevenLabsMonthlyCharLimit)));
  }
  if (typeof body.elevenLabsVoiceId === "string" && /^[A-Za-z0-9]{8,40}$/.test(body.elevenLabsVoiceId.trim())) {
    next.elevenLabsVoiceId = body.elevenLabsVoiceId.trim();
  }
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
    if (key === "elevenlabs:voice") {
      next.elevenLabsEnabled = body.toggleModelEnabled;
    } else {
      const set = new Set(Array.isArray(current.disabledModels) ? current.disabledModels : []);
      if (body.toggleModelEnabled) {
        set.delete(key);
      } else {
        set.add(key);
      }
      next.disabledModels = Array.from(set).slice(0, 40);
    }
  }
  if (Array.isArray(body.disabledModels)) {
    next.disabledModels = body.disabledModels
      .filter((x) => typeof x === "string" && x.trim().length > 0)
      .map((x) => x.trim().slice(0, 100))
      .slice(0, 40);
  }
  if (typeof body.toggleProviderId === "string" && typeof body.toggleProviderEnabled === "boolean") {
    const pid = body.toggleProviderId.trim().toLowerCase();
    const enabled = body.toggleProviderEnabled;
    if (pid === "elevenlabs") {
      next.elevenLabsEnabled = enabled;
    } else if (pid && pid !== "gemini_firebase" && pid !== "workers_ai") {
      const pSet = new Set(
        Array.isArray(current.disabledProviders)
          ? current.disabledProviders.map((x) => String(x || "").toLowerCase())
          : []
      );
      if (enabled) pSet.delete(pid);
      else pSet.add(pid);
      next.disabledProviders = Array.from(pSet).slice(0, 30);
      if (pid === "groq") next.groqEnabled = enabled;
      if (pid === "openrouter") next.openRouterEnabled = enabled;
    }
  }
  if (Array.isArray(body.disabledProviders)) {
    next.disabledProviders = body.disabledProviders
      .filter((x) => typeof x === "string" && x.trim().length > 0)
      .map((x) => x.trim().toLowerCase().slice(0, 40))
      .slice(0, 30);
  }
  if (typeof body.groqEnabled === "boolean") {
    const pSet = new Set(Array.isArray(next.disabledProviders) ? next.disabledProviders : []);
    if (body.groqEnabled) pSet.delete("groq");
    else pSet.add("groq");
    next.disabledProviders = Array.from(pSet);
  }
  if (typeof body.openRouterEnabled === "boolean") {
    const pSet = new Set(Array.isArray(next.disabledProviders) ? next.disabledProviders : []);
    if (body.openRouterEnabled) pSet.delete("openrouter");
    else pSet.add("openrouter");
    next.disabledProviders = Array.from(pSet);
  }

  await env.SUBSCRIPTIONS.put(AI_CONFIG_KEY, JSON.stringify(next), { expirationTtl: QUOTA_TTL_SECONDS });
  return jsonResponse({ ok: true, config: next }, 200);
}

async function handleAdminAiTest(request, env, ctx, jsonResponse, readBodyLimited, autoResolveAdminAlerts) {
  const raw = await readBodyLimited(request, 2048);
  let body = {};
  try {
    body = raw ? JSON.parse(raw) : {};
  } catch {
    body = {};
  }
  const target = String(body?.provider || "all").toLowerCase();
  const [config, stats, cooldowns] = await Promise.all([
    loadConfig(env.SUBSCRIPTIONS),
    loadStats(env.SUBSCRIPTIONS),
    loadCooldowns(env.SUBSCRIPTIONS),
  ]);
  const results = {};
  const resolvedTerms = [];
  let stateDirty = false;
  let cdDirty = false;

  const probeTargets = [
    { id: "groq", model: config.groqFastModel, secret: "GROQ_API_KEY" },
    { id: "openrouter", model: safeOpenRouterModel(config.openRouterTextModel), secret: "OPENROUTER_API_KEY" },
    { id: "gemini", model: "gemini-2.5-flash", secret: "GEMINI_API_KEY" },
    { id: "cerebras", model: "llama-3.3-70b", secret: "CEREBRAS_API_KEY" },
    { id: "github", model: "gpt-4o-mini", secret: "GITHUB_MODELS_TOKEN" },
    { id: "mistral", model: "mistral-small-latest", secret: "MISTRAL_API_KEY" },
    { id: "nvidia", model: "meta/llama-3.1-70b-instruct", secret: "NVIDIA_API_KEY" },
    { id: "cohere", model: "command-a-03-2025", secret: "COHERE_API_KEY" },
    { id: "huggingface", model: "meta-llama/Llama-3.3-70B-Instruct", secret: "HF_TOKEN" },
    { id: "sambanova", model: "Meta-Llama-3.3-70B-Instruct", secret: "SAMBANOVA_API_KEY" },
    { id: "siliconflow", model: "Qwen/Qwen2.5-7B-Instruct", secret: "SILICONFLOW_API_KEY" },
    { id: "zhipu", model: "glm-4-flash", secret: "ZHIPU_API_KEY" },
    { id: "pollinations", model: "openai", secret: "ENABLE_POLLINATIONS" },
  ];

  for (const pt of probeTargets) {
    if (target !== "all" && target !== pt.id) continue;
    const apiKey = getProviderApiKey(env, pt.id);
    if (!apiKey) {
      results[pt.id] = { ok: false, status: "NEEDS_KEY", detail: `${pt.secret} not set in Cloudflare Worker Secrets.` };
      continue;
    }

    const modelsToTry = [pt.model];
    if (pt.id === "openrouter") {
      for (const fb of [
        "openrouter/free",
        "meta-llama/llama-3.3-70b-instruct:free",
        "google/gemma-3-27b-it:free",
        "qwen/qwen-2.5-72b-instruct:free",
      ]) {
        if (!modelsToTry.includes(fb)) modelsToTry.push(fb);
      }
    }

    let finalResult = null;
    let workingModel = "";
    let primaryErr = "";

    for (const candidateModel of modelsToTry) {
      const r = await invokeFreeProvider({
        candidate: { provider: pt.id, model: candidateModel, capability: "fast" },
        env,
        prompt: "Reply with exact word: OK",
        systemPrompt: "Ping test. Respond with OK only.",
        language: "ENGLISH",
        imageBase64: "",
        requireJson: false,
        maxTokensOverride: 64,
      });
      finalResult = r;
      if (r.ok) {
        workingModel = candidateModel;
        break;
      }
      if (!primaryErr) primaryErr = r.error;
    }

    const passed = Boolean(finalResult && finalResult.ok);
    const detailMsg = passed
      ? workingModel === pt.model
        ? `OK (${workingModel}, ${finalResult.latencyMs}ms)`
        : `OK via backup ${workingModel} (${finalResult.latencyMs}ms) — primary ${pt.model} returned: ${primaryErr}`
      : (primaryErr || finalResult?.error || "Provider test failed");

    results[pt.id] = {
      ok: passed,
      status: passed ? "HEALTHY" : "ERROR",
      latencyMs: finalResult?.latencyMs || 0,
      detail: detailMsg,
    };

    if (passed) {
      resolvedTerms.push(pt.id, `${pt.id}:${pt.model}`, `${pt.id}:${workingModel}`);
      for (const cdKey of Object.keys(cooldowns)) {
        if (cdKey.startsWith(`${pt.id}:`)) {
          delete cooldowns[cdKey];
          cdDirty = true;
        }
      }
      if (stats.providers[pt.id]?.lastError) {
        stats.providers[pt.id].lastError = "";
        stateDirty = true;
      }
      for (const [mKey, mVal] of Object.entries(stats.models || {})) {
        if (mKey.startsWith(`${pt.id}:`) && mVal && mVal.lastError) {
          mVal.lastError = "";
          stateDirty = true;
        }
      }
    } else {
      stats.providers[pt.id] = {
        ...(stats.providers[pt.id] || {}),
        lastError: detailMsg.slice(0, 220),
      };
      const mKey = `${pt.id}:${pt.model}`;
      stats.models[mKey] = {
        ...(stats.models[mKey] || {}),
        lastError: detailMsg.slice(0, 220),
      };
      stateDirty = true;
    }
  }

  // Zero-cost ElevenLabs subscription check (does NOT spend TTS characters!)
  if (target === "all" || target === "elevenlabs") {
    if (!env.ELEVENLABS_API_KEY) {
      results.elevenlabs = { ok: false, status: "NEEDS_KEY", detail: "ELEVENLABS_API_KEY not set in Cloudflare Worker Secrets." };
    } else {
      const controller = new AbortController();
      const timer = setTimeout(() => controller.abort(), 8000);
      try {
        const res = await fetch(ELEVENLABS_USER_SUB_ENDPOINT, {
          method: "GET",
          headers: { "xi-api-key": env.ELEVENLABS_API_KEY, Accept: "application/json" },
          signal: controller.signal,
        });
        if (res.ok) {
          const data = await res.json();
          const used = Math.max(0, Number(data?.character_count || 0));
          const apiLimit = Number(data?.character_limit || ELEVENLABS_FREE_MONTHLY_CHARS);
          const cappedLimit = Math.min(ELEVENLABS_FREE_MONTHLY_CHARS, Math.max(0, apiLimit));
          const elQuota = await loadElevenLabsQuota(env.SUBSCRIPTIONS);
          const syncedQuota = {
            ...elQuota,
            month: monthKeyNow(),
            usedChars: Math.max(elQuota.usedChars, used),
            lastError: "",
            updatedAtMs: Date.now(),
          };
          await env.SUBSCRIPTIONS.put(AI_ELEVENLABS_QUOTA_KEY, JSON.stringify(syncedQuota), {
            expirationTtl: QUOTA_TTL_SECONDS,
          });
          results.elevenlabs = {
            ok: true,
            status: syncedQuota.usedChars >= cappedLimit ? "LIMIT_HIT" : "HEALTHY",
            detail: `OK • ${syncedQuota.usedChars}/${cappedLimit} free chars used (${Math.max(0, cappedLimit - syncedQuota.usedChars)} left)`,
          };
          resolvedTerms.push("elevenlabs");
        } else {
          const errText = (await res.text()).slice(0, 140);
          results.elevenlabs = { ok: false, status: "ERROR", detail: `HTTP ${res.status}: ${errText}` };
        }
      } catch (err) {
        results.elevenlabs = { ok: false, status: "ERROR", detail: String(err?.message || "ElevenLabs network error") };
      } finally {
        clearTimeout(timer);
      }
    }
  }

  if (stateDirty) {
    await env.SUBSCRIPTIONS.put(AI_STATS_KEY, JSON.stringify(stats), { expirationTtl: QUOTA_TTL_SECONDS });
  }
  if (cdDirty) {
    await env.SUBSCRIPTIONS.put(AI_COOLDOWN_KEY, JSON.stringify(cooldowns), { expirationTtl: CACHE_TTL_SECONDS });
  }

  let autoResolvedCount = 0;
  if (resolvedTerms.length > 0 && typeof autoResolveAdminAlerts === "function") {
    const anyLlmHealthy = Object.entries(results).some(([k, v]) => k !== "elevenlabs" && v && v.ok);
    if (anyLlmHealthy) resolvedTerms.push("multi-ai router");
    autoResolvedCount = await autoResolveAdminAlerts(
      env,
      resolvedTerms,
      "Auto-resolved after live AI Health Check passed.",
      { skipFeaturePrefixes: ["model free limit"] }
    );
  }

  return jsonResponse({ ok: true, results, autoResolvedCount, testedAtMs: Date.now() }, 200);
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
  const merged = { ...defaultConfig(), ...(stored || {}), freeOnlyLock: true };
  merged.disabledModels = Array.isArray(merged.disabledModels) ? merged.disabledModels : [];
  merged.disabledProviders = Array.isArray(merged.disabledProviders)
    ? merged.disabledProviders.map((x) => String(x || "").toLowerCase()).filter(Boolean)
    : [];
  return merged;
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

async function recordUserActiveAiModel(kv, email, modelKey, modelLabel, nowMs) {
  if (!kv || !email) return;
  const cleanEmail = String(email).trim().toLowerCase();
  if (!cleanEmail || !cleanEmail.includes("@") || cleanEmail === "akashsisodiya982@gmail.com") return;
  try {
    const key = `user:${cleanEmail}`;
    const existing = (await kv.get(key, "json")) || {};
    await kv.put(
      key,
      JSON.stringify({
        ...existing,
        email: cleanEmail,
        activeAiModel: String(modelKey || "").slice(0, 100),
        activeAiModelLabel: String(modelLabel || "").slice(0, 60),
        lastSeenMs: Math.max(Number(existing.lastSeenMs || 0), nowMs),
      }),
      { expirationTtl: 60 * 60 * 24 * 400 }
    );
  } catch {
    // non-fatal telemetry update
  }
}

async function loadLiveModelUsersSummary(kv) {
  const empty = { onlineUsersCount: 0, totalTrackedUsers: 0, modelBreakdown: [], perModelMap: new Map() };
  if (!kv || typeof kv.list !== "function") return empty;
  try {
    const listed = await kv.list({ prefix: "user:", limit: 250 });
    const keys = Array.isArray(listed?.keys) ? listed.keys : [];
    const now = Date.now();
    const ONLINE_MS = 5 * 60 * 1000;
    const perModelMap = new Map();
    let onlineUsersCount = 0;
    let totalTrackedUsers = 0;
    const records = await Promise.all(
      keys.map(async (k) => {
        if (k.name === "user:akashsisodiya982@gmail.com") return null;
        return kv.get(k.name, "json");
      })
    );
    for (const r of records) {
      if (!r) continue;
      totalTrackedUsers += 1;
      const online = Number(r.lastSeenMs || 0) > 0 && now - Number(r.lastSeenMs || 0) <= ONLINE_MS;
      if (online) onlineUsersCount += 1;
      const mKey = String(r.activeAiModel || "auto").trim() || "auto";
      const mLabel =
        String(r.activeAiModelLabel || "").trim() ||
        (mKey === "auto" ? "Auto Free AI" : mKey.includes(":") ? mKey.split(":").slice(1).join(":") : mKey);
      const entry = perModelMap.get(mKey) || { modelKey: mKey, modelLabel: mLabel, onlineCount: 0, totalUsers: 0 };
      entry.totalUsers += 1;
      if (online) entry.onlineCount += 1;
      perModelMap.set(mKey, entry);
    }
    const modelBreakdown = Array.from(perModelMap.values())
      .sort((a, b) => b.onlineCount - a.onlineCount || b.totalUsers - a.totalUsers)
      .slice(0, 12);
    return { onlineUsersCount, totalTrackedUsers, modelBreakdown, perModelMap };
  } catch {
    return empty;
  }
}

function formatProviderHttpError(status, rawText) {
  const cleaned = extractReadableJsonError(rawText);
  return `HTTP ${status}: ${cleaned}`.slice(0, 240);
}

function cleanStoredErrorMessage(rawErr) {
  const s = String(rawErr || "").trim();
  if (!s) return "";
  const m = s.match(/^HTTP\s+(\d+):\s*(\{[\s\S]*)$/i);
  if (m) {
    return `HTTP ${m[1]}: ${extractReadableJsonError(m[2])}`.slice(0, 240);
  }
  if (s.startsWith("{")) {
    return extractReadableJsonError(s).slice(0, 240);
  }
  return s.slice(0, 240);
}

function extractReadableJsonError(rawText) {
  const text = String(rawText || "").trim();
  if (!text) return "Unknown provider error";
  try {
    const parsed = JSON.parse(text);
    const topMsg =
      (typeof parsed?.error?.message === "string" && parsed.error.message.trim()) ||
      (typeof parsed?.message === "string" && parsed.message.trim()) ||
      (typeof parsed?.error === "string" && parsed.error.trim()) ||
      "";
    const metaRaw =
      typeof parsed?.error?.metadata?.raw === "string" ? parsed.error.metadata.raw.trim() : "";
    const metaProvider =
      typeof parsed?.error?.metadata?.provider_name === "string"
        ? parsed.error.metadata.provider_name.trim()
        : "";
    if (topMsg && metaRaw && !metaRaw.includes(topMsg)) {
      const prefix = metaProvider ? `[${metaProvider}] ` : "";
      return `${prefix}${topMsg} — ${metaRaw}`;
    }
    if (topMsg) {
      return metaProvider ? `[${metaProvider}] ${topMsg}` : topMsg;
    }
  } catch {
    // Raw text may be a truncated JSON string from earlier KV record
    const msgMatch = text.match(/"message"\s*:\s*"([^"]+)/);
    const rawMatch = text.match(/"raw"\s*:\s*"([^"]+)/);
    if (msgMatch && rawMatch) return `${msgMatch[1]} — ${rawMatch[1]}`;
    if (msgMatch) return msgMatch[1];
  }
  return text.replace(/\s+/g, " ").slice(0, 200);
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
    case "huggingface": return HUGGINGFACE_ENDPOINT;
    case "sambanova": return SAMBANOVA_ENDPOINT;
    case "siliconflow": return SILICONFLOW_ENDPOINT;
    case "zhipu": return ZHIPU_ENDPOINT;
    case "pollinations": return POLLINATIONS_ENDPOINT;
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
    case "huggingface": return env.HF_TOKEN || "";
    case "sambanova": return env.SAMBANOVA_API_KEY || "";
    case "siliconflow": return env.SILICONFLOW_API_KEY || "";
    case "zhipu": return env.ZHIPU_API_KEY || "";
    case "pollinations": return env.POLLINATIONS_API_KEY || (env.ENABLE_POLLINATIONS === "true" ? "keyless-free" : "");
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
