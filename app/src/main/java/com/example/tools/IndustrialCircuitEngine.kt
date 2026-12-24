package com.example.tools

enum class IndustrialStarterType(
    val shortTitle: String,
    val fullTitle: String,
    val subtitle: String,
    val hasReverse: Boolean,
    val usesTimer: Boolean
) {
    DOL_1(
        shortTitle = "Direct 1 sens",
        fullTitle = "Démarrage direct 1 sens (DOL)",
        subtitle = "Q1 + KM1 + F1 + auto-maintien 13-14 + M1 (3~)",
        hasReverse = false,
        usesTimer = false
    ),
    REV_2(
        shortTitle = "Direct 2 sens",
        fullTitle = "Inversion de sens (2 sens)",
        subtitle = "KM1 / KM2 avec verrouillage électrique croisé",
        hasReverse = true,
        usesTimer = false
    ),
    STAR_DELTA(
        shortTitle = "Étoile-Triangle",
        fullTitle = "Démarrage Étoile-Triangle (Y-Δ)",
        subtitle = "Réduction du courant de démarrage (~33%) via KT1",
        hasReverse = false,
        usesTimer = true
    ),
    STATOR_RES(
        shortTitle = "Résistances",
        fullTitle = "Résistances statoriques (2 temps)",
        subtitle = "Insertion R1-R2-R3 puis shuntage par KM2",
        hasReverse = false,
        usesTimer = true
    ),
    COMPONENTS(
        shortTitle = "Composants",
        fullTitle = "Catalogue IEC des composants",
        subtitle = "Symboles, bornes normalisées et rôles industriels",
        hasReverse = false,
        usesTimer = false
    )
}

enum class MotorDirection {
    STOP,
    FORWARD,
    REVERSE
}

enum class MotorCoupling(val label: String) {
    OFF("Arrêt"),
    DIRECT("Direct"),
    STAR("Étoile (Y)"),
    DELTA("Triangle (Δ)"),
    RESISTOR("Résistances (R)")
}

data class IndustrialCircuitState(
    val starterType: IndustrialStarterType = IndustrialStarterType.DOL_1,
    val q1Closed: Boolean = true,          // Disjoncteur / Sectionneur
    val f1Tripped: Boolean = false,        // Relais thermique déclenché (contact 95-96 ouvert)
    val s0Pressed: Boolean = false,        // BP Arrêt (NC ouvert quand appuyé)
    val km1: Boolean = false,              // Contacteur ligne / sens 1
    val km2: Boolean = false,              // Contacteur sens 2 / Étoile / Shunt
    val km3: Boolean = false,              // Contacteur Triangle
    val timerRemainingSec: Float = 0f,     // Temps restant sur KT1
    val timerDurationSec: Float = 3.5f,    // Réglage KT1
    val nominalCurrentA: Float = 12.0f,    // In du moteur
    val motorDirection: MotorDirection = MotorDirection.STOP,
    val coupling: MotorCoupling = MotorCoupling.OFF,
    val currentDrawA: Float = 0f,
    val rpm: Int = 0,
    val h1RunGreen: Boolean = false,
    val h2FaultRed: Boolean = false,
    val h3AuxAmber: Boolean = false,
    val lastEvent: String = "Circuit prêt. Ferme Q1 puis appuie sur S1."
) {
    val isEnergizedControl: Boolean get() = q1Closed && !f1Tripped && !s0Pressed
    val isMotorRunning: Boolean get() = motorDirection != MotorDirection.STOP
}

data class IndustrialComponentSpec(
    val code: String,
    val name: String,
    val role: String,
    val terminals: String,
    val category: String
)

object IndustrialCircuitEngine {

    val catalog: List<IndustrialComponentSpec> = listOf(
        IndustrialComponentSpec(
            code = "Q1",
            name = "Disjoncteur / Sectionneur",
            role = "Isole le circuit du réseau et protège contre les courts-circuits.",
            terminals = "1-2, 3-4, 5-6 (Puissance) • 13-14 (Aux.)",
            category = "Protection"
        ),
        IndustrialComponentSpec(
            code = "KM",
            name = "Contacteur électromagnétique",
            role = "Commande l'alimentation du moteur à distance via une bobine A1-A2.",
            terminals = "1-2, 3-4, 5-6 (P) • 13-14 (NO) • 21-22 (NC) • A1-A2",
            category = "Commande"
        ),
        IndustrialComponentSpec(
            code = "F1",
            name = "Relais thermique",
            role = "Protège le moteur contre les surcharges prolongées et la marche en monophasé.",
            terminals = "1-2, 3-4, 5-6 (Bilames) • 95-96 (NC) • 97-98 (NO Défaut)",
            category = "Protection"
        ),
        IndustrialComponentSpec(
            code = "S0",
            name = "Bouton-poussoir Arrêt",
            role = "Contact normalement fermé (NC) coupant l'auto-maintien pour arrêter le moteur.",
            terminals = "1-2 (NC)",
            category = "Dialogue"
        ),
        IndustrialComponentSpec(
            code = "S1 / S2",
            name = "Boutons-poussoirs Marche",
            role = "Contacts normalement ouverts (NO) envoyant l'impulsion de démarrage sens 1 ou sens 2.",
            terminals = "3-4 (NO)",
            category = "Dialogue"
        ),
        IndustrialComponentSpec(
            code = "KT1",
            name = "Relais temporisé (Travail)",
            role = "Retarde la commutation Étoile → Triangle ou le shuntage des résistances statoriques.",
            terminals = "A1-A2 (Bobine) • 55-56 (NC) • 67-68 (NO)",
            category = "Temporisation"
        ),
        IndustrialComponentSpec(
            code = "R1-R3",
            name = "Bloc de résistances statoriques",
            role = "Limite la tension aux bornes du stator pendant le démarrage avant shuntage par KM2.",
            terminals = "Entrée U1-V1-W1 • Sortie moteur",
            category = "Démarrage"
        ),
        IndustrialComponentSpec(
            code = "H1 / H2",
            name = "Voyants de signalisation",
            role = "H1 Vert = Marche • H2 Rouge = Défaut thermique F1 • H3 Orange = Sens 2 / Étoile.",
            terminals = "X1 - X2",
            category = "Signalisation"
        ),
        IndustrialComponentSpec(
            code = "M1",
            name = "Moteur asynchrone triphasé",
            role = "Convertit l'énergie électrique 3~ en énergie mécanique (rotation horaire / anti-horaire).",
            terminals = "U1, V1, W1 • U2, V2, W2 • PE (Terre)",
            category = "Actionneur"
        )
    )

    fun switchStarter(current: IndustrialCircuitState, target: IndustrialStarterType): IndustrialCircuitState {
        return IndustrialCircuitState(
            starterType = target,
            q1Closed = current.q1Closed,
            timerDurationSec = current.timerDurationSec,
            nominalCurrentA = current.nominalCurrentA,
            lastEvent = "Schéma chargé : ${target.fullTitle}. Ferme Q1 puis appuie sur S1."
        )
    }

    fun toggleQ1(state: IndustrialCircuitState): IndustrialCircuitState {
        val nextClosed = !state.q1Closed
        if (!nextClosed) {
            return recomputeOutputs(
                state.copy(
                    q1Closed = false,
                    km1 = false,
                    km2 = false,
                    km3 = false,
                    timerRemainingSec = 0f,
                    lastEvent = "Q1 ouvert : alimentation puissance et commande coupée (sécurité)."
                )
            )
        }
        return recomputeOutputs(
            state.copy(
                q1Closed = true,
                lastEvent = "Q1 fermé : circuit sous tension, prêt pour S1${if (state.starterType.hasReverse) " / S2" else ""}."
            )
        )
    }

    fun pressStopS0(state: IndustrialCircuitState): IndustrialCircuitState {
        return recomputeOutputs(
            state.copy(
                km1 = false,
                km2 = false,
                km3 = false,
                timerRemainingSec = 0f,
                lastEvent = "Arrêt S0 actionné (contact 1-2 ouvert) : bobines retombées, moteur à l'arrêt."
            )
        )
    }

    fun pressStartS1(state: IndustrialCircuitState): IndustrialCircuitState {
        if (!state.q1Closed) {
            return state.copy(lastEvent = "Impossible de démarrer : ferme d'abord le sectionneur Q1 !")
        }
        if (state.f1Tripped) {
            return state.copy(lastEvent = "Défaut thermique F1 actif (95-96 ouvert) : réarme F1 d'abord !")
        }
        return when (state.starterType) {
            IndustrialStarterType.DOL_1 -> recomputeOutputs(
                state.copy(
                    km1 = true,
                    km2 = false,
                    km3 = false,
                    lastEvent = "S1 pressé : KM1 alimenté + auto-maintien 13-14. Moteur en marche directe !"
                )
            )
            IndustrialStarterType.REV_2 -> {
                if (state.km2) {
                    state.copy(lastEvent = "Verrouillage électrique KM2 actif ! Appuie sur S0 avant de passer en Sens 1.")
                } else {
                    recomputeOutputs(
                        state.copy(
                            km1 = true,
                            km2 = false,
                            km3 = false,
                            lastEvent = "Sens 1 (Avant) actif via KM1. Le contact NC KM1 verrouille KM2."
                        )
                    )
                }
            }
            IndustrialStarterType.STAR_DELTA -> {
                if (state.km1 && (state.km2 || state.km3)) return state
                recomputeOutputs(
                    state.copy(
                        km1 = true,
                        km2 = true,
                        km3 = false,
                        timerRemainingSec = state.timerDurationSec,
                        lastEvent = "Temps 1 : KM1 + KM2 (Étoile Y). Courant réduit (~33%), KT1 compte..."
                    )
                )
            }
            IndustrialStarterType.STATOR_RES -> {
                if (state.km1) return state
                recomputeOutputs(
                    state.copy(
                        km1 = true,
                        km2 = false,
                        km3 = false,
                        timerRemainingSec = state.timerDurationSec,
                        lastEvent = "Temps 1 : KM1 fermé, démarrage sur résistances R1-R2-R3. KT1 compte..."
                    )
                )
            }
            IndustrialStarterType.COMPONENTS -> state
        }
    }

    fun pressStartS2(state: IndustrialCircuitState): IndustrialCircuitState {
        if (!state.starterType.hasReverse) {
            return state.copy(lastEvent = "Ce schéma n'a pas de bouton S2 (inversion).")
        }
        if (!state.q1Closed) {
            return state.copy(lastEvent = "Ferme d'abord Q1 avant de lancer le Sens 2 !")
        }
        if (state.f1Tripped) {
            return state.copy(lastEvent = "Défaut thermique F1 actif : réarme F1 d'abord !")
        }
        if (state.km1) {
            return state.copy(lastEvent = "Verrouillage électrique KM1 actif ! Appuie sur S0 avant d'inverser vers S2.")
        }
        return recomputeOutputs(
            state.copy(
                km1 = false,
                km2 = true,
                km3 = false,
                lastEvent = "Sens 2 (Arrière) actif via KM2 : phases L1 et L3 inversées !"
            )
        )
    }

    fun toggleThermalFaultF1(state: IndustrialCircuitState): IndustrialCircuitState {
        val nextFault = !state.f1Tripped
        if (nextFault) {
            return recomputeOutputs(
                state.copy(
                    f1Tripped = true,
                    km1 = false,
                    km2 = false,
                    km3 = false,
                    timerRemainingSec = 0f,
                    lastEvent = "SURCHARGE F1 : contact 95-96 ouvert (arrêt moteur), contact 97-98 fermé (voyant H2 rouge)."
                )
            )
        }
        return recomputeOutputs(
            state.copy(
                f1Tripped = false,
                lastEvent = "Relais thermique F1 réarmé (95-96 refermé). Tu peux redémarrer avec S1."
            )
        )
    }

    fun stepTimer(state: IndustrialCircuitState, deltaSec: Float): IndustrialCircuitState {
        if (!state.q1Closed || state.f1Tripped || state.timerRemainingSec <= 0f) return state
        val remaining = (state.timerRemainingSec - deltaSec).coerceAtLeast(0f)
        if (remaining > 0f) {
            return state.copy(timerRemainingSec = remaining)
        }
        return when (state.starterType) {
            IndustrialStarterType.STAR_DELTA -> recomputeOutputs(
                state.copy(
                    km1 = true,
                    km2 = false,
                    km3 = true,
                    timerRemainingSec = 0f,
                    lastEvent = "Fin KT1 : ouverture KM2 (Étoile) puis fermeture KM3 (Triangle Δ). Régime nominal !"
                )
            )
            IndustrialStarterType.STATOR_RES -> recomputeOutputs(
                state.copy(
                    km1 = true,
                    km2 = true,
                    km3 = false,
                    timerRemainingSec = 0f,
                    lastEvent = "Fin KT1 : KM2 ferme et court-circuite les résistances R1-R2-R3. Régime nominal !"
                )
            )
            else -> state.copy(timerRemainingSec = 0f)
        }
    }

    private fun recomputeOutputs(state: IndustrialCircuitState): IndustrialCircuitState {
        val direction = when {
            !state.q1Closed || state.f1Tripped -> MotorDirection.STOP
            state.starterType == IndustrialStarterType.REV_2 -> when {
                state.km1 && !state.km2 -> MotorDirection.FORWARD
                state.km2 && !state.km1 -> MotorDirection.REVERSE
                else -> MotorDirection.STOP
            }
            state.km1 -> MotorDirection.FORWARD
            else -> MotorDirection.STOP
        }

        val coupling = when {
            direction == MotorDirection.STOP -> MotorCoupling.OFF
            state.starterType == IndustrialStarterType.STAR_DELTA -> when {
                state.km2 -> MotorCoupling.STAR
                state.km3 -> MotorCoupling.DELTA
                else -> MotorCoupling.OFF
            }
            state.starterType == IndustrialStarterType.STATOR_RES -> when {
                state.km2 -> MotorCoupling.DIRECT
                else -> MotorCoupling.RESISTOR
            }
            else -> MotorCoupling.DIRECT
        }

        val currentDraw = when (coupling) {
            MotorCoupling.OFF -> 0f
            MotorCoupling.STAR -> state.nominalCurrentA * 0.58f
            MotorCoupling.RESISTOR -> state.nominalCurrentA * 0.72f
            MotorCoupling.DELTA, MotorCoupling.DIRECT -> state.nominalCurrentA
        }

        val rpm = when (coupling) {
            MotorCoupling.OFF -> 0
            MotorCoupling.STAR -> 980
            MotorCoupling.RESISTOR -> 1120
            MotorCoupling.DELTA, MotorCoupling.DIRECT -> 1450
        }

        return state.copy(
            motorDirection = direction,
            coupling = coupling,
            currentDrawA = currentDraw,
            rpm = rpm,
            h1RunGreen = direction == MotorDirection.FORWARD,
            h2FaultRed = state.f1Tripped,
            h3AuxAmber = direction == MotorDirection.REVERSE || coupling == MotorCoupling.STAR || coupling == MotorCoupling.RESISTOR
        )
    }
}
