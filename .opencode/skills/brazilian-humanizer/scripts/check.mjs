#!/usr/bin/env node
import fs from "node:fs";

// Preserva ZWJ (\u200D) quando une sequências de emoji compostas (ex.: 👩‍💻, 🏳️‍🌈),
// mas continua detectando e removendo ZWJ solto e outros caracteres invisíveis.
const INVISIBLE_RE =
  /[\u200B\u200C\u2060\uFEFF\u00AD\u202F]|(?<![\p{Extended_Pictographic}\p{Emoji_Modifier}\uFE0F])\u200D|\u200D(?!\p{Extended_Pictographic})/gu;

const CHATBOT_RESIDUE = [
  /(?<!\p{L})ótima pergunta(?!\p{L})/iu,
  /(?<!\p{L})excelente pergunta(?!\p{L})/iu,
  /(?<!\p{L})você tem toda razão(?!\p{L})/iu,
  /com certeza!/i,
  /espero ter ajudado/i,
  /fico à disposição/i,
  /me avise se quiser que eu aprofunde/i,
  /se precisar de mais alguma coisa/i,
];

const NOT_X_BUT_Y = [
  /(?<!\p{L})não (?:é |são |se trata )?(?:apenas|só|somente)(?!\p{L})[^.!?\n]{2,90}(?<!\p{L})(?:mas|e sim)(?!\p{L})/iu,
  /(?<!\p{L})não (?:é|são|se trata) (?:apenas|só|somente)(?!\p{L})[^.!?\n]{2,90}[,.;]\s*(?:é|são|trata-se)(?!\p{L})/iu,
  /(?<!\p{L})mais do que(?!\p{L})[^.!?\n]{2,60},\s*(?:é|são|trata-se)(?!\p{L})/iu,
];

const STAGED_OPENERS = [
  /(?<!\p{L})temos o prazer de anunciar(?!\p{L})/iu,
  /(?<!\p{L})estamos empolgados em anunciar(?!\p{L})/iu,
  /(?<!\p{L})vamos mergulhar(?!\p{L})/iu,
  /(?<!\p{L})vale ressaltar que(?!\p{L})/iu,
  /(?<!\p{L})é importante destacar que(?!\p{L})/iu,
  /(?<!\p{L})cabe mencionar que(?!\p{L})/iu,
  /(?<!\p{L})a parte que ninguém conta(?!\p{L})/iu,
  /(?<!\p{L})em sua essência(?!\p{L})/iu,
  /(?<!\p{L})o que realmente importa(?!\p{L})/iu,
  /(?<!\p{L})no fim das contas(?!\p{L})/iu,
  /(?<!\p{L})e é aí que a mágica acontece(?!\p{L})/iu,
];

const CALQUES_PTBR = [
  /(?<!\p{L})mergulho profundo(?!\p{L})/iu,
  /(?<!\p{L})virada de jogo(?!\p{L})/iu,
  /(?<!\p{L})sem costura(?!\p{L})/iu,
  /(?<!\p{L})no coração d[aoe](?!\p{L})/iu,
  /(?<!\p{L})capacitar usuários(?!\p{L})/iu,
  /(?<!\p{L})navegar pelo cenário(?!\p{L})/iu,
  /(?<!\p{L})a fim de(?!\p{L})/iu,
  /(?<!\p{L})com o objetivo de(?!\p{L})/iu,
];

const AI_VOCAB_PTBR = [
  "crucial",
  "cenário",
  "ecossistema",
  "potencializar",
  "alavancar",
  "robusto",
  "robusta",
  "vibrante",
  "jornada",
  "holístico",
  "holística",
  "paradigma",
  "catalisador",
  "testemunho",
  "fomentar",
  "incomparável",
  "revolucionar",
  "desbloquear",
];

const TRAILING_GERUNDS =
  /,\s*(garantindo|destacando|refletindo|promovendo|proporcionando|assegurando|demonstrando|impulsionando|elevando)\b/gi;

const EMOJI_HEADING_OR_BULLET =
  /^(?:#{1,6}\s+|[-*+]\s+)(?:\p{Extended_Pictographic})/u;

const SMALL_PT_WORDS = new Set([
  "a", "o", "as", "os", "um", "uma", "uns", "umas",
  "de", "da", "do", "das", "dos", "em", "na", "no", "nas", "nos",
  "para", "pra", "por", "pelo", "pela", "com", "sem", "sob", "sobre",
  "e", "ou", "mas", "que", "se", "ao", "aos", "à", "às",
]);

function stripCodeAndFrontmatter(text) {
  let out = text.replace(/^---\r?\n[\s\S]*?\r?\n---\r?\n?/, (m) =>
    "\n".repeat(m.split(/\r?\n/).length - 1)
  );
  // Preserve line numbers when masking fenced code blocks
  out = out.replace(/```[\s\S]*?```/g, (block) =>
    block
      .split(/\r?\n/)
      .map(() => "")
      .join("\n")
  );
  // Mask inline code, URLs and direct double-quoted citations (quotes are protected)
  out = out.replace(/`[^`\n]+`/g, " ");
  out = out.replace(/https?:\/\/\S+/g, " ");
  out = out.replace(/"[^"\n]{1,200}"/g, " ");
  return out;
}

function isNumericRange(line, index) {
  const before = line[index - 1] || "";
  const after = line[index + 1] || "";
  return /\d/.test(before) && /\d/.test(after);
}

function isTitleCasePtBr(headingText) {
  const clean = headingText
    .replace(/\[([^\]]+)\]\([^)]+\)/g, "$1")
    .replace(/[^\p{L}\s]/gu, " ")
    .trim();
  const words = clean.split(/\s+/).filter(Boolean);
  if (words.length < 4) return false;
  let contentWords = 0;
  let capitalizedAfterFirst = 0;
  for (let i = 1; i < words.length; i++) {
    const w = words[i];
    if (w.length <= 2 || SMALL_PT_WORDS.has(w.toLowerCase())) continue;
    // Ignore ALL CAPS acronyms like API, PDF, PT
    if (w === w.toUpperCase()) continue;
    contentWords++;
    if (/^\p{Lu}\p{Ll}+/u.test(w)) capitalizedAfterFirst++;
  }
  return contentWords >= 3 && capitalizedAfterFirst / contentWords >= 0.75;
}

export function cleanInvisible(text) {
  return text.replace(INVISIBLE_RE, (ch) => (ch === "\u202F" ? " " : ""));
}

export function analyzeText(rawText) {
  const findings = [];
  const add = (severity, rule, line, detail) => {
    findings.push({ severity, rule, line, detail });
  };

  // 1. Check invisible Unicode on raw text
  const rawLines = rawText.split(/\r?\n/);
  rawLines.forEach((line, idx) => {
    const matches = line.match(INVISIBLE_RE);
    if (matches) {
      add(
        "critica",
        "unicode-invisivel",
        idx + 1,
        `${matches.length} caractere(s) Unicode invisivel(is) encontrado(s)`
      );
    }
  });

  const clean = stripCodeAndFrontmatter(rawText);
  const lines = clean.split(/\r?\n/);

  let boldBulletRun = 0;
  const vocabCounts = new Map();

  lines.forEach((line, idx) => {
    const lineNum = idx + 1;
    const trimmed = line.trim();
    if (!trimmed) {
      boldBulletRun = 0;
      return;
    }

    // Ignore markdown table rows for prose rules
    if (/^\|.*\|$/.test(trimmed)) return;

    // Travessao / meia-risca / hifen solto como travessao
    for (let i = 0; i < line.length; i++) {
      const ch = line[i];
      if (ch === "—" || (ch === "–" && !isNumericRange(line, i))) {
        // Allow fiction dialogue at start of line
        if (trimmed.startsWith("— ") && i === line.indexOf("—")) continue;
        add("critica", "travessao", lineNum, `Travessao/meia-risca ("${ch}") no meio da frase`);
        break;
      }
    }
    if (/\s-\s/.test(trimmed) && !/^[-*+]\s/.test(trimmed)) {
      add("alta", "hifen-travessao", lineNum, 'Hifen solto (" - ") usado como travessao');
    }

    // Chatbot residue
    for (const re of CHATBOT_RESIDUE) {
      const m = trimmed.match(re);
      if (m) add("critica", "residuo-chatbot", lineNum, `Residuo de chatbot: "${m[0]}"`);
    }

    // Not X but Y
    for (const re of NOT_X_BUT_Y) {
      const m = trimmed.match(re);
      if (m) add("alta", "nao-apenas-x-mas-y", lineNum, `Contraste artificial: "${m[0].slice(0, 60)}"`);
    }

    // Staged openers
    for (const re of STAGED_OPENERS) {
      const m = trimmed.match(re);
      if (m) add("alta", "aquecimento-vazio", lineNum, `Abertura/fechamento de enchimento: "${m[0]}"`);
    }

    // Calques
    for (const re of CALQUES_PTBR) {
      const m = trimmed.match(re);
      if (m) add("alta", "calque-ingles", lineNum, `Traducao literal do ingles: "${m[0]}"`);
    }

    // Emoji decorating headings or bullets
    if (EMOJI_HEADING_OR_BULLET.test(trimmed)) {
      add("alta", "emoji-decorativo", lineNum, "Emoji decorando titulo ou item de lista");
    }

    // Title Case in PT-BR headings
    const headingMatch = trimmed.match(/^#{1,6}\s+(.+)$/);
    if (headingMatch && isTitleCasePtBr(headingMatch[1])) {
      add("alta", "title-case", lineNum, `Titulo em Title Case: "${headingMatch[1]}"`);
    }

    // Trailing gerunds
    for (const m of trimmed.matchAll(TRAILING_GERUNDS)) {
      add("media", "gerundio-vazio", lineNum, `Gerundio no fim da frase: "${m[0].trim()}"`);
    }

    // Repeated bold-label bullets
    if (/^[-*+]\s+\*\*[^*]+:\*\*/.test(trimmed)) {
      boldBulletRun++;
      if (boldBulletRun === 3) {
        add(
          "media",
          "bullet-rotulo-negrito",
          lineNum,
          "Sequencia de 3 ou mais bullets com rotulo em negrito e dois-pontos"
        );
      }
    } else {
      boldBulletRun = 0;
    }

    // AI vocab count across text
    const lower = trimmed.toLowerCase();
    for (const word of AI_VOCAB_PTBR) {
      const re = new RegExp(`(?<!\\p{L})${word}(?!\\p{L})`, "gu");
      const matches = lower.match(re);
      if (matches) {
        vocabCounts.set(word, (vocabCounts.get(word) || 0) + matches.length);
      }
    }
  });

  // Report AI vocab only when clustered (>= 2 distinct terms or >= 3 total hits)
  const totalVocabHits = [...vocabCounts.values()].reduce((a, b) => a + b, 0);
  if (vocabCounts.size >= 2 || totalVocabHits >= 3) {
    const list = [...vocabCounts.entries()]
      .map(([w, c]) => `${w} (${c}x)`)
      .join(", ");
    add("media", "vocabulario-ia", 0, `Acúmulo de termos cliches de IA: ${list}`);
  }

  // Stylometry: sentence length & burstiness
  const prose = lines
    .filter((l) => {
      const t = l.trim();
      return t && !t.startsWith("#") && !/^\|.*\|$/.test(t) && !/^[-*+]\s/.test(t);
    })
    .join(" ");

  const sentences = prose
    .split(/(?<=[.!?])\s+/)
    .map((s) => s.trim())
    .filter((s) => s.split(/\s+/).length >= 3);

  const lengths = sentences.map((s) => s.split(/\s+/).length);
  const avgWords =
    lengths.length > 0 ? lengths.reduce((a, b) => a + b, 0) / lengths.length : 0;
  const variance =
    lengths.length > 1
      ? lengths.reduce((sum, n) => sum + (n - avgWords) ** 2, 0) / lengths.length
      : 0;
  const stdDev = Math.sqrt(variance);

  if (lengths.length >= 6 && stdDev < 3.5) {
    add(
      "media",
      "ritmo-uniforme",
      0,
      `Frases com tamanho muito uniforme (desvio padrao ${stdDev.toFixed(1)} palavras em ${lengths.length} frases)`
    );
  }

  const counts = {
    critica: findings.filter((f) => f.severity === "critica").length,
    alta: findings.filter((f) => f.severity === "alta").length,
    media: findings.filter((f) => f.severity === "media").length,
  };

  return {
    passed: counts.critica === 0 && counts.alta === 0,
    counts,
    stats: {
      sentences: lengths.length,
      avgWordsPerSentence: Number(avgWords.toFixed(1)),
      sentenceLengthStdDev: Number(stdDev.toFixed(1)),
    },
    findings,
  };
}

function main() {
  const args = process.argv.slice(2);
  let asJson = false;
  let doClean = false;
  let useStdin = false;
  let filePath = null;

  for (const a of args) {
    if (a === "--json") asJson = true;
    else if (a === "--clean") doClean = true;
    else if (a === "--stdin" || a === "-") useStdin = true;
    else if (!a.startsWith("-")) filePath = a;
  }

  if (!useStdin && !filePath) {
    console.error("Uso: node scripts/check.mjs <arquivo.md> [--json] [--clean]");
    console.error("     node scripts/check.mjs --stdin [--json] [--clean]");
    process.exit(2);
  }

  const raw = useStdin
    ? fs.readFileSync(0, "utf8")
    : fs.readFileSync(filePath, "utf8");

  if (doClean) {
    const cleaned = cleanInvisible(raw);
    if (filePath && !useStdin) {
      fs.writeFileSync(filePath, cleaned, "utf8");
      console.log(`Limpeza de Unicode invisivel concluida em ${filePath}.`);
    } else {
      process.stdout.write(cleaned);
    }
    return;
  }

  const result = analyzeText(raw);

  if (asJson) {
    console.log(JSON.stringify(result, null, 2));
  } else {
    console.log(
      `Status: ${result.passed ? "OK" : "AJUSTAR"} | critica: ${result.counts.critica}, alta: ${result.counts.alta}, media: ${result.counts.media}`
    );
    console.log(
      `Ritmo: ${result.stats.sentences} frases, media ${result.stats.avgWordsPerSentence} palavras, desvio ${result.stats.sentenceLengthStdDev}`
    );
    for (const f of result.findings) {
      const loc = f.line > 0 ? `L${f.line}` : "geral";
      console.log(`- [${f.severity.toUpperCase()}] (${f.rule}) ${loc}: ${f.detail}`);
    }
  }

  process.exit(result.passed ? 0 : 1);
}

const isMain =
  process.argv[1] &&
  import.meta.url.endsWith(process.argv[1].replace(/\\/g, "/").split("/").pop());

if (isMain) {
  main();
}
