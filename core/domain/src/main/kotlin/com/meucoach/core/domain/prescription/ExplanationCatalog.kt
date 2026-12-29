package com.meucoach.core.domain.prescription

data class RuleExplanation(val id: String, val title: String)

data class EvidenceExplanation(val id: String, val title: String, val source: String)

/**
 * Human-readable labels for the IDs cited by the deterministic engine.
 * Titles are short paraphrases of docs/SPORTS_SCIENCE.md; the raw ID is always
 * preserved so the explanation remains auditable even for an uncatalogued ID.
 */
object ExplanationCatalog {
    private val rules = mapOf(
        "R-ZONE-01" to RuleExplanation("R-ZONE-01", "Zonas pelo limite de esforço"),
        "R-DATA-01" to RuleExplanation("R-DATA-01", "Falta de dado nunca vira zero"),
        "R-READY-01" to RuleExplanation(
            "R-READY-01",
            "Prontidão combina check-in, sono, variabilidade e FC de repouso",
        ),
        "R-READY-03" to RuleExplanation("R-READY-03", "Prontidão limita a intensidade"),
        "R-READY-04" to RuleExplanation("R-READY-04", "Sono curto bloqueia treino forte"),
        "R-READY-06" to RuleExplanation(
            "R-READY-06",
            "Sem o check-in de hoje, o treino forte não é liberado",
        ),
        "R-LOAD-03" to RuleExplanation(
            "R-LOAD-03",
            "Carga subindo rápido é um sinal de alerta, não uma meta de treino",
        ),
        "R-LOAD-04" to RuleExplanation(
            "R-LOAD-04",
            "Carga estimada pelo esforço percebido: conserva, nunca libera aumento",
        ),
        "R-PLAN-02" to RuleExplanation("R-PLAN-02", "No máximo 2 treinos fortes por semana"),
        "R-PLAN-03" to
            RuleExplanation(
                "R-PLAN-03",
                "O longão é a sessão mais longa da semana; 45 a 60 min, mirando 25–30% do volume",
            ),
        "R-PLAN-04" to RuleExplanation("R-PLAN-04", "Descarga a cada 4ª semana de carga demonstrada"),
        "R-PLAN-05" to RuleExplanation("R-PLAN-05", "Redução de volume antes da prova"),
        "R-PLAN-06" to RuleExplanation("R-PLAN-06", "80% do tempo em ritmo fácil"),
        "R-PLAN-07" to RuleExplanation("R-PLAN-07", "Calor pede ajuste conservador"),
        "R-PLAN-08" to RuleExplanation(
            "R-PLAN-08",
            "Esteira vale no calor e no treino forte, com um regime por vez",
        ),
        "R-MOD-01" to RuleExplanation(
            "R-MOD-01",
            "Dose conta igual; ritmo da rua e da esteira não se misturam",
        ),
        "R-CAL-02" to RuleExplanation("R-CAL-02", "Sem calibração, prescrever pelo esforço percebido"),
        "R-CAL-01" to RuleExplanation(
            "R-CAL-01",
            "Prova ou teste recente define seu índice de aptidão e sua FC no limite",
        ),
        "R-ACT-01" to RuleExplanation(
            "R-ACT-01",
            "Ritmo constante ou final forte; queda acima de 3% indica fadiga",
        ),
        "R-ACT-02" to RuleExplanation(
            "R-ACT-02",
            "FC alta com ritmo estável sugere fadiga ou calor",
        ),
        "R-SAFE-01" to RuleExplanation("R-SAFE-01", "Sinal de alerta interrompe o treino"),
        "R-SAFE-04" to RuleExplanation(
            "R-SAFE-04",
            "Problema recente relatado pede cautela hoje, sem bloquear o treino",
        ),
        "R-PLAN-01" to RuleExplanation(
            "R-PLAN-01",
            "O volume cresce no máximo 6%, e só depois de uma semana cumprida com todas as travas liberadas",
        ),
        "R-PLAN-09" to RuleExplanation(
            "R-PLAN-09",
            "Mudar o perfil gera uma revisão sugerida — nunca aplicada sozinha",
        ),
        "R-PLAN-10" to RuleExplanation(
            "R-PLAN-10",
            "Sem treino forte na semana da prova e corte conservador antes dela",
        ),
        "R-PLAN-11" to RuleExplanation(
            "R-PLAN-11",
            "Meta de prova sem data não reduz o volume antes da prova",
        ),
        "R-PLAN-12" to RuleExplanation(
            "R-PLAN-12",
            "Seu dia preferido vale quando a semana permite; a dose segue as regras",
        ),
        "R-PLAN-13" to RuleExplanation(
            "R-PLAN-13",
            "Mudar o treino de dia mantém o mesmo treino com o mesmo tempo",
        ),
        "R-PRESC-01" to RuleExplanation("R-PRESC-01", "A prescrição do dia mantém o plano"),
        "R-PRESC-02" to RuleExplanation("R-PRESC-02", "Ajuste do dia reduz, nunca aumenta"),
        "R-PRESC-03" to RuleExplanation("R-PRESC-03", "Cada dia tem uma decisão só, igual em todas as telas"),
        "R-PRESC-04" to RuleExplanation("R-PRESC-04", "Iniciante não recebe treino forte no dia"),
        "R-RACE-01" to RuleExplanation(
            "R-RACE-01",
            "Prova na rua conclui sozinha; na esteira, só com confirmação",
        ),
        "R-RACE-02" to RuleExplanation(
            "R-RACE-02",
            "Ritmo e passagens de referência a partir da meta",
        ),
        "R-RACE-03" to RuleExplanation(
            "R-RACE-03",
            "Previsão de tempo a partir da sua forma recente, com faixa de segurança",
        ),
        "R-RACE-04" to RuleExplanation(
            "R-RACE-04",
            "Recuperação após a prova, sem treino forte e sem longão",
        ),
        "R-LVL-01" to RuleExplanation(
            "R-LVL-01",
            "Você já tem consistência para subir para intermediário. Você aceita?",
        ),
        "R-LVL-02" to RuleExplanation(
            "R-LVL-02",
            "Você já tem carga estável e prova para subir para avançado. Você aceita?",
        ),
        "R-PER-01" to RuleExplanation(
            "R-PER-01",
            "Blocos até a prova por distância; sem data, só plano geral",
        ),
        "R-PER-02" to RuleExplanation(
            "R-PER-02",
            "Sessões por fase e nível, com trava de iniciante",
        ),
        "R-PER-03" to RuleExplanation(
            "R-PER-03",
            "Oportunidade de treino forte: a semana propõe e o dia confirma",
        ),
        "R-PER-04" to RuleExplanation(
            "R-PER-04",
            "Escolha do estímulo por etapa do treino, nível e distância da prova",
        ),
        "R-COLD-01" to RuleExplanation(
            "R-COLD-01",
            "Entrada: com prova recente, o app libera 1 treino forte curto, sem aumentar o volume",
        ),
        "R-START-01" to RuleExplanation(
            "R-START-01",
            "Começo: caminhada-corrida por adesão, sem treino forte, longão ou acelerações",
        ),
        "R-START-02" to RuleExplanation(
            "R-START-02",
            "Dor em um ponto, passada alterada ou piora no dia seguinte: reduzir ou descansar",
        ),
        "R-START-03" to RuleExplanation(
            "R-START-03",
            "Esforço conversável: se não conseguir falar em frases completas, caminhe mais",
        ),
        "R-START-04" to RuleExplanation(
            "R-START-04",
            "Formatura após 25 min contínuos conversáveis ou 12 semanas; calibração só depois",
        ),
        // The Fase B time-progression rule stays out of the active catalog
        // while it has no emitter (ADR 0090/T-38; SPORTS_SCIENCE §14).
        "R-PLAN-15" to RuleExplanation(
            "R-PLAN-15",
            "Primeira semana sem histórico: teto inicial conservador pela sua experiência",
        ),
        "R-PLAN-16" to RuleExplanation(
            "R-PLAN-16",
            "Caminhar hoje em vez de correr, pela sua escolha: mesma duração, fora do volume de corrida",
        ),
        "R-PLAN-17" to RuleExplanation(
            "R-PLAN-17",
            "Primeira semana a partir do histórico importado: volume demonstrado mantido, sem aumento",
        ),
        "R-FEEDBACK-01" to RuleExplanation(
            "R-FEEDBACK-01",
            "Planejado × executado descreve a diferença, sem julgar",
        ),
        "R-FEEDBACK-02" to RuleExplanation(
            "R-FEEDBACK-02",
            "Aderência ao plano do dia resumida em estrelas",
        ),
        "R-REVIEW-01" to RuleExplanation(
            "R-REVIEW-01",
            "A semana é um retrato do que aconteceu; o que falta de dado aparece como falta",
        ),
        "R-TRENDS-01" to RuleExplanation(
            "R-TRENDS-01",
            "Comparar meses descreve o que mudou, sem nota nem julgamento",
        ),
    )

    private val evidence = mapOf(
        "EV-SEILER-2010" to EvidenceExplanation(
            "EV-SEILER-2010",
            "Distribuição de intensidade",
            "Seiler, IJSPP 2010",
        ),
        "EV-ACSM-2018" to EvidenceExplanation(
            "EV-ACSM-2018",
            "Progressão inicial de exercício",
            "ACSM's Guidelines for Exercise Testing and Prescription, 2018",
        ),
        "EV-RELPH-2023" to EvidenceExplanation(
            "EV-RELPH-2023",
            "Programas couch-to-5k",
            "Relph et al., IJERPH 2023",
        ),
        "EV-OOMS-2013" to EvidenceExplanation(
            "EV-OOMS-2013",
            "Start to Run",
            "Ooms et al., BMC Public Health 2013",
        ),
        "EV-BOK-2022" to EvidenceExplanation(
            "EV-BOK-2022",
            "Talk test",
            "Bok et al., Sports Med 2022",
        ),
        "EV-ACSM-2023" to EvidenceExplanation(
            "EV-ACSM-2023",
            "Segurança no calor",
            "ACSM Expert Consensus, Curr Sports Med Rep 2023",
        ),
        "EV-DANIELS-2014" to EvidenceExplanation(
            "EV-DANIELS-2014",
            "Ritmos e economia de corrida",
            "Daniels, Daniels' Running Formula, 2014",
        ),
        "EV-ABBISS-2008" to EvidenceExplanation(
            "EV-ABBISS-2008",
            "Estratégias de pacing",
            "Abbiss & Laursen, Sports Med 2008",
        ),
        "EV-RIEGEL-1981" to EvidenceExplanation(
            "EV-RIEGEL-1981",
            "Predição de prova",
            "Riegel, American Scientist 1981",
        ),
        "EV-SAW-2016" to EvidenceExplanation(
            "EV-SAW-2016",
            "Check-in subjetivo",
            "Saw et al., BJSM 2016",
        ),
        "EV-GABBETT-2016" to EvidenceExplanation(
            "EV-GABBETT-2016",
            "Carga recente vs. acumulada",
            "Gabbett, BJSM 2016",
        ),
        "EV-IMPELLIZZERI-2020" to EvidenceExplanation(
            "EV-IMPELLIZZERI-2020",
            "Limites da carga recente",
            "Impellizzeri et al., Sports Med 2020",
        ),
        "EV-FOSTER-2001" to EvidenceExplanation(
            "EV-FOSTER-2001",
            "Carga pelo esforço percebido",
            "Foster et al., JSCR 2001",
        ),
        "EV-ELY-2007" to EvidenceExplanation(
            "EV-ELY-2007",
            "Impacto do clima",
            "Ely et al., MSSE 2007",
        ),
        "EV-FRIEL-2018" to EvidenceExplanation(
            "EV-FRIEL-2018",
            "Zonas pelo limite de esforço",
            "Friel, The Triathlete's Training Bible, 2018",
        ),
        "EV-PFITZINGER-2008" to EvidenceExplanation(
            "EV-PFITZINGER-2008",
            "Longão e volume",
            "Pfitzinger & Douglas, Advanced Marathoning, 2008",
        ),
        "EV-BOSQUET-2007" to EvidenceExplanation(
            "EV-BOSQUET-2007",
            "Redução antes da prova",
            "Bosquet et al., MSSE 2007",
        ),
        "EV-HALSON-2014" to EvidenceExplanation(
            "EV-HALSON-2014",
            "Recuperação após a prova",
            "Halson, Sports Med 2014",
        ),
        "EV-MUJIKA-2003" to EvidenceExplanation(
            "EV-MUJIKA-2003",
            "Redução antes da prova",
            "Mujika & Padilla, MSSE 2003",
        ),
        "EV-ISSURIN-2010" to EvidenceExplanation(
            "EV-ISSURIN-2010",
            "Periodização em blocos",
            "Issurin, Sports Med 2010",
        ),
        "EV-PLEWS-2013" to EvidenceExplanation(
            "EV-PLEWS-2013",
            "Variabilidade cardíaca",
            "Plews et al., Sports Med 2013",
        ),
        "EV-BUCHHEIT-2014" to EvidenceExplanation(
            "EV-BUCHHEIT-2014",
            "FC de repouso e variabilidade",
            "Buchheit, Front Physiol 2014",
        ),
        "EV-WALSH-2021" to EvidenceExplanation(
            "EV-WALSH-2021",
            "Sono e recuperação",
            "Walsh et al., BJSM 2021",
        ),
        "EV-WATSON-2015" to EvidenceExplanation(
            "EV-WATSON-2015",
            "Sono recomendado",
            "Watson et al., Sleep 2015",
        ),
        "EV-JONES-1996" to EvidenceExplanation(
            "EV-JONES-1996",
            "Regra do 1% na esteira e custo da corrida na rua",
            "Jones & Doust, Journal of Sports Sciences, 1996",
        ),
        "EV-MILLER-2019" to EvidenceExplanation(
            "EV-MILLER-2019",
            "Esteira × rua: respostas submáximas comparáveis, com ressalvas",
            "Miller et al., Sports Med, 2019",
        ),
        "EV-SHAHIDI-2026" to EvidenceExplanation(
            "EV-SHAHIDI-2026",
            "Rua mais cara que a esteira a 1% perto do limiar ventilatório",
            "Shahidi et al., PLoS ONE, 2026",
        ),
        "EV-VANHOOREN-2020" to EvidenceExplanation(
            "EV-VANHOOREN-2020",
            "Biomecânica de esteira motorizada comparável à da rua",
            "Van Hooren et al., Sports Med, 2020",
        ),
        "EV-INJURY-2015" to EvidenceExplanation(
            "EV-INJURY-2015",
            "Lesões em quem está começando a correr",
            "Videbæk et al., Sports Med 2015",
        ),
        "EV-LINDMAN-2025" to EvidenceExplanation(
            "EV-LINDMAN-2025",
            "Problema prévio de corrida e nova lesão",
            "Lindman et al., Eur J Sport Sci, 2025",
        ),
    )

    fun rule(id: String): RuleExplanation = rules[id] ?: RuleExplanation(id, id)

    fun evidence(id: String): EvidenceExplanation = evidence[id] ?: EvidenceExplanation(id, id, "")

    fun hasRule(id: String): Boolean = id in rules

    fun hasEvidence(id: String): Boolean = id in evidence

    /**
     * Every catalogued rule for the vocabulary gate (ADR 0071 F1).
     * Additive and internal: same-module tests enumerate the titles the
     * goldens never reach. No text changes here.
     */
    internal fun allRules(): List<RuleExplanation> = rules.values.toList()

    /** Every catalogued evidence for the vocabulary gate (ADR 0071 F1). */
    internal fun allEvidence(): List<EvidenceExplanation> = evidence.values.toList()
}
