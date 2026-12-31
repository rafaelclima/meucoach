import assert from "node:assert/strict";
import test from "node:test";
import { analyzeText, cleanInvisible } from "../scripts/check.mjs";

test("detecta padroes tipicos de IA em PT-BR", () => {
  const slop = [
    "## 🚀 Como Aumentar Suas Vendas Online",
    "",
    "Ótima pergunta! É importante destacar que nossa solução — construída no coração do ecossistema digital — não é apenas uma ferramenta rápida, mas uma virada de jogo crucial, garantindo resultados incríveis.",
    "",
    "- **Velocidade:** A velocidade é maior.",
    "- **Clareza:** A clareza aumentou.",
    "- **Escala:** A escala melhorou.",
  ].join("\n");

  const res = analyzeText(slop);
  assert.equal(res.passed, false);
  assert.ok(res.counts.critica >= 2, "esperava travessao e residuo de chatbot");
  assert.ok(res.counts.alta >= 4, "esperava emoji, title case, aquecimento, contraste e calque");
  assert.ok(
    res.findings.some((f) => f.rule === "aquecimento-vazio"),
    "esperava detectar 'É importante destacar que'"
  );
  assert.ok(res.counts.media >= 2, "esperava gerundio, vocabulario e bullets com rotulo");
});

test("nao gera falso positivo em texto natural em PT-BR", () => {
  const human = [
    "## Como atualizamos o painel de cobranças",
    "",
    "No mês passado, vários clientes reclamaram que o PDF demorava para abrir no celular.",
    "Reduzimos o peso das imagens de 3 MB para 180 KB e trocamos a fonte embutida.",
    "Entre 2024–2026 o tempo médio caiu de 4 segundos para menos de 1 segundo.",
    "",
    "```bash",
    "npx skills add freitasbtw/brazilian-humanizer --list",
    "```",
  ].join("\n");

  const res = analyzeText(human);
  assert.equal(res.passed, true);
  assert.equal(res.counts.critica, 0);
  assert.equal(res.counts.alta, 0);
});

test("detecta e limpa caracteres Unicode invisiveis", () => {
  const dirty = "Texto\u200B com\uFEFF marca\u00AD invisível\u202Faqui.";
  const res = analyzeText(dirty);
  assert.equal(res.passed, false);
  assert.equal(res.counts.critica, 1);

  const cleaned = cleanInvisible(dirty);
  assert.equal(cleaned, "Texto com marca invisível aqui.");
  assert.equal(analyzeText(cleaned).counts.critica, 0);
});

test("protege citacoes diretas entre aspas", () => {
  const withQuote =
    'O entrevistado disse: "Essa mudança é uma virada de jogo crucial para o ecossistema."';
  const res = analyzeText(withQuote);
  assert.equal(res.passed, true);
  assert.equal(res.counts.critica, 0);
  assert.equal(res.counts.alta, 0);
});

test("detecta expressoes com fronteira em letra acentuada", () => {
  const opener = analyzeText(
    "É importante destacar que a nossa solução reduz o tempo de resposta."
  );
  assert.equal(opener.passed, false);
  assert.ok(opener.findings.some((f) => f.rule === "aquecimento-vazio"));

  const notOnly = analyzeText(
    "Não só acelera o processo, mas reduz os custos da operação."
  );
  assert.equal(notOnly.passed, false);
  assert.ok(notOnly.findings.some((f) => f.rule === "nao-apenas-x-mas-y"));

  const moreThan = analyzeText(
    "Mais do que um editor, é uma plataforma completa."
  );
  assert.equal(moreThan.passed, false);
  assert.ok(moreThan.findings.some((f) => f.rule === "nao-apenas-x-mas-y"));

  const noFalsePositive = analyzeText(
    "Ele não sócio da empresa, mas cliente antigo."
  );
  assert.equal(
    noFalsePositive.findings.some((f) => f.rule === "nao-apenas-x-mas-y"),
    false
  );
});

test("preserva emojis compostos com ZWJ e remove invisiveis soltos", () => {
  const withEmojis = "Time de produto 👩‍💻, revisão 👩🏽‍💻, orgulho 🏳️‍🌈 e família 👨‍👩‍👧‍👦.";
  const cleanRes = analyzeText(withEmojis);
  assert.equal(cleanRes.passed, true);
  assert.equal(cleanRes.counts.critica, 0);
  assert.equal(cleanInvisible(withEmojis), withEmojis);

  const mixed = "Dev 👩‍💻 com\u200DZWJ solto e\u200Bespaco invisivel.";
  const mixedRes = analyzeText(mixed);
  assert.equal(mixedRes.passed, false);
  assert.equal(mixedRes.counts.critica, 1);

  const cleaned = cleanInvisible(mixed);
  assert.equal(cleaned, "Dev 👩‍💻 comZWJ solto eespaco invisivel.");
  assert.equal(analyzeText(cleaned).counts.critica, 0);
});

test("detecta contraste 'nao e so X, e Y' na mesma frase e em duas frases", () => {
  const singleSentence = analyzeText("Não é só uma ferramenta, é uma revolução.");
  assert.equal(singleSentence.passed, false);
  assert.ok(singleSentence.findings.some((f) => f.rule === "nao-apenas-x-mas-y"));

  const twoSentences = analyzeText(
    "Não é apenas um editor que abre em menos de um segundo. É uma virada de jogo para o time."
  );
  assert.equal(twoSentences.passed, false);
  assert.ok(twoSentences.findings.some((f) => f.rule === "nao-apenas-x-mas-y"));

  const neutral = analyzeText(
    "Não é só isso que precisamos revisar hoje. Amanhã fechamos o cronograma."
  );
  assert.equal(
    neutral.findings.some((f) => f.rule === "nao-apenas-x-mas-y"),
    false
  );
});
