package axelotol.modules.impl.combat.crystal;

import java.util.List;

public final class CrystalTactics {
    private CrystalTactics() {}

    public record Threat(float beforeDamage, float afterDamage, boolean live, boolean offensive) {}

    public static boolean shouldYieldToMelee(boolean cycleYield, boolean meleeUrgent, boolean hasLiveBlast,
                                             boolean hasLethalShot, boolean waitingSpawn) {
        if (hasLiveBlast || hasLethalShot || waitingSpawn) return false;
        return cycleYield || meleeUrgent;
    }

    public static boolean shouldYieldLiveBlastToMelee(boolean hasLethalBlast, boolean liveDangerToSelf,
                                                      boolean highValueMeleeImminent, float bestLiveEnemyDamage) {
        if (hasLethalBlast || liveDangerToSelf || !highValueMeleeImminent) return false;
        return bestLiveEnemyDamage < 12.0f;
    }

    public static boolean shouldTrackHostileRetaliation(boolean live, boolean offensive, float selfDamage) {
        return live && !offensive && selfDamage > 2.5f;
    }

    public static float scoreOffensiveBlast(float enemyDamage, float selfDamage, float targetHealth, float selfHealth,
                                            int targetHurtTime, float interceptAlignment, float knockbackPinAlignment,
                                            boolean feetLevel) {
        return scoreOffensiveBlast(enemyDamage, selfDamage, targetHealth, selfHealth,
                targetHurtTime, interceptAlignment, knockbackPinAlignment, feetLevel, false);
    }

    public static float scoreOffensiveBlast(float enemyDamage, float selfDamage, float targetHealth, float selfHealth,
                                            int targetHurtTime, float interceptAlignment, float knockbackPinAlignment,
                                            boolean feetLevel, boolean recentTotemPop) {
        boolean lethal = enemyDamage >= targetHealth;
        float selfRatio = Math.clamp(selfDamage / Math.max(1.0f, selfHealth), 0.0f, 1.0f);
        float selfWeight = lethal ? 0.35f : (0.42f + 0.45f * selfRatio);
        float score = enemyDamage + (lethal ? 12.0f : 0.0f) - selfDamage * selfWeight;
        if (recentTotemPop) {
            score += enemyDamage >= 7.0f ? 3.2f : 1.6f;
        }
        if (targetHurtTime <= 2) score += 1.2f;
        else if (targetHurtTime >= 6 && enemyDamage >= 10.0f) score += 0.45f;
        else if (!lethal && !recentTotemPop && targetHurtTime >= 7 && enemyDamage < 6.0f) score -= 0.85f;
        if (enemyDamage >= targetHealth * 0.65f) score += 1.5f;
        score += Math.clamp(interceptAlignment, -0.5f, 1.0f) * 0.45f;
        score += Math.clamp(knockbackPinAlignment, -0.5f, 1.0f) * 0.35f;
        if (feetLevel) score += 0.30f;
        return score;
    }

    public static float effectiveRequiredDamage(float configuredMin, float targetHealth,
                                                boolean facePlace, boolean weakArmor,
                                                boolean webbed, boolean recentTotemPop) {
        float required = configuredMin;
        if (recentTotemPop) {
            required = Math.min(required, 2.0f);
        }
        if (facePlace) {
            if (targetHealth <= 8.5f || weakArmor) required = Math.min(required, 1.5f);
            else if (webbed) required = Math.min(required, Math.max(2.5f, required * 0.8f));
        }
        return required;
    }

    public static boolean allowOptimisticBaseCrystal(boolean hardAc, boolean baseInFlight, int attempts, boolean spaceClear) {
        if (hardAc || !baseInFlight || !spaceClear) return false;
        return attempts == 1;
    }

    public static boolean allowOptimisticAnchorStep(boolean hardAc, boolean stepInFlight, int attempts) {
        if (hardAc || !stepInFlight) return false;
        return attempts == 1;
    }

    public static boolean allowPostStopCityPlace(boolean hardAc, int ticksSinceStop, boolean baseValid,
                                                 float enemyDamage, float minDamage, boolean lethal) {
        if (hardAc || !baseValid || ticksSinceStop < 1) return false;
        return lethal || enemyDamage >= Math.max(minDamage, 4.5f);
    }

    public static int adaptivePredictionTicks(int basePrediction, int pingMs, double measuredLatencyMs,
                                              float stability, double horizontalSpeedSq, boolean webbed) {
        if (basePrediction <= 0 || webbed) return 0;
        if (horizontalSpeedSq < 0.0012) return 0;
        double rtt = Math.max(0.0, Math.max(pingMs, measuredLatencyMs * 0.85));
        float pingBonus = (float) Math.clamp((rtt - 40.0) / 70.0, 0.0, 2.0);
        float stabScale = 0.55f + 0.45f * Math.clamp(stability, 0.0f, 1.0f);
        float raw = (basePrediction + pingBonus) * stabScale;
        if (horizontalSpeedSq < 0.012) raw *= 0.75f;
        int cap = Math.min(6, basePrediction + 2);
        return Math.clamp(Math.round(raw), 1, cap);
    }

    public static int adaptiveSpawnWaitTicks(int pingMs, double measuredLatencyMs) {
        double rtt = Math.max(Math.max(0.0, pingMs), Math.max(0.0, measuredLatencyMs));
        return Math.clamp((int) Math.ceil((rtt + 55.0) / 50.0), 2, 6);
    }

    public static float effectiveMaxSelfDamage(float configuredMaxSelf, float selfHealth,
                                               boolean hasTotem, boolean lethal) {
        float hardCap = Math.max(0.0f, Math.min(configuredMaxSelf, selfHealth - 1.0f));
        if (lethal || hasTotem || selfHealth > 12.0f) return hardCap;
        return Math.min(hardCap, Math.max(2.0f, selfHealth * 0.55f));
    }

    public static boolean shouldMineMovingTarget(double targetHorizontalSpeedSq, float mineTicks, boolean webbed) {
        if (webbed || mineTicks <= 4.0f) return true;
        return targetHorizontalSpeedSq <= 0.018;
    }

    public static float scoreBreakReadiness(float baseScore, boolean alreadyAimed, double rotationDiffDeg,
                                            boolean legitRotation, boolean chainableBase, boolean activeComboBase,
                                            boolean lethal) {
        float score = baseScore;
        if (alreadyAimed) {
            score += legitRotation ? 1.6f : 0.85f;
        } else if (legitRotation && rotationDiffDeg > 68.0 && !lethal) {
            score -= 2.2f;
        } else {
            score -= (float) Math.min(0.6, rotationDiffDeg * 0.004);
        }
        if (chainableBase) score += 0.55f;
        if (activeComboBase) score += 0.40f;
        return score;
    }

    public static float combineHorizonDamage(float currentDamage, float midDamage, float predictedDamage,
                                             boolean breaking, float stability) {
        if (breaking) {
            return currentDamage * 0.78f + midDamage * 0.14f + predictedDamage * 0.08f;
        }
        float s = Math.clamp(stability, 0.0f, 1.0f);
        float wCurrent = 0.55f - 0.25f * s;
        float wMid = 0.25f;
        float wPred = 1.0f - wCurrent - wMid;
        return currentDamage * wCurrent + midDamage * wMid + predictedDamage * wPred;
    }

    public static boolean allowPreemptiveSiteDeny(boolean hostileRetaliationActive, boolean enemyArmedWithExplosive,
                                                  boolean liveHostileThreat, float siteDamage,
                                                  float maxSelfDamage, float selfHealth) {
        if (enemyArmedWithExplosive && (siteDamage >= selfHealth - 1.5f
                || (selfHealth <= 10.0f && siteDamage >= selfHealth * 0.70f))) {
            return true;
        }
        if (!hostileRetaliationActive || (!enemyArmedWithExplosive && !liveHostileThreat)) return false;
        float limit = maxSelfDamage > 0 ? maxSelfDamage : 4.0f;
        return siteDamage > Math.min(limit, selfHealth * 0.55f) || siteDamage >= selfHealth - 2.0f;
    }

    public static boolean preferAnchorOverPlace(int anchorStage, float anchorScore, boolean anchorLethal,
                                                float placeScore, boolean placeLethal) {
        if (placeScore <= 0) return anchorScore > 0;
        if (anchorScore <= 0) return false;
        if (anchorLethal && !placeLethal) return true;
        if (placeLethal && !anchorLethal && anchorStage > 0) return false;
        float margin = switch (anchorStage) {
            case 0 -> -0.5f;
            case 1 -> 1.5f;
            default -> 3.5f;
        };
        return anchorScore > placeScore + margin;
    }

    public static boolean preferWebOverOffense(boolean webManaged, boolean hasLiveBlast, boolean hasLethalBlast,
                                               float bestBlastDamage, float minDamage) {
        return preferWebOverOffense(webManaged, hasLiveBlast, hasLethalBlast, bestBlastDamage, minDamage, false);
    }

    public static boolean preferWebOverOffense(boolean webManaged, boolean hasLiveBlast, boolean hasLethalBlast,
                                               float bestBlastDamage, float minDamage, boolean escapingTarget) {
        if (hasLiveBlast || hasLethalBlast) return false;
        if (bestBlastDamage <= 0) return true;
        if (!webManaged) return false;
        if (escapingTarget) return true;
        return bestBlastDamage < Math.max(minDamage, 7.0f);
    }

    public static boolean shouldMineCoverForTerrain(float blockBlastResistance, String terrainSetting,
                                                    CrystalTerrain.Mode detectedMode) {
        if (blockBlastResistance > 6.0f) return true;
        if ("Да".equals(terrainSetting)) return false;
        if ("Нет".equals(terrainSetting)) return true;
        return detectedMode == CrystalTerrain.Mode.INTACT;
    }

    public static boolean allowRevealMine(boolean isLiveBlast, float currentDamage, float minDamage,
                                          float afterDamage, float mineTicks, boolean continuingSameBlock) {
        if (isLiveBlast || mineTicks <= 0 || !Float.isFinite(mineTicks)) return false;
        if (currentDamage < Math.max(minDamage, 3.5f)) {
            float budget = continuingSameBlock ? 70.0f : 60.0f;
            return mineTicks <= budget && afterDamage >= Math.max(minDamage + 2.0f, 6.0f)
                    && (afterDamage - currentDamage) >= 4.0f;
        }
        if (currentDamage >= Math.max(minDamage + 1.5f, 5.5f)) return false;
        if (mineTicks > (continuingSameBlock ? 8.0f : 5.0f)) return false;
        float gain = afterDamage - currentDamage;
        if (gain < Math.max(5.5f, mineTicks * 1.1f)) return false;
        return afterDamage >= Math.max(currentDamage * 1.6f, minDamage + 4.0f);
    }

    public static boolean shouldPreserveActiveMine(float miningProgress, float remainingTicks,
                                                   boolean hasLiveBlast, boolean hasLethalAction,
                                                   float candidateOffenseDamage, float minDamage) {
        if (hasLiveBlast || hasLethalAction) return false;
        if (miningProgress <= 0.0f || remainingTicks <= 0.0f || !Float.isFinite(remainingTicks)) return false;
        if (candidateOffenseDamage <= 0.0f) return miningProgress > 0.05f;
        if (miningProgress < 0.35f && remainingTicks > 5.0f) return false;
        return candidateOffenseDamage < Math.max(minDamage + 3.5f, 8.0f);
    }

    public static boolean shouldHoldActiveMineTool(boolean equippedPendingStart, boolean waitingStopConfirm,
                                                   int ticksSinceStop, int stopWaitBudget,
                                                   float progress, float remainingTicks,
                                                   boolean hasLiveBlast, boolean hasLethalAction,
                                                   float candidateOffenseDamage, float minDamage) {
        if (hasLethalAction) return false;
        if (waitingStopConfirm) {
            return !hasLiveBlast && ticksSinceStop >= 0 && ticksSinceStop <= stopWaitBudget;
        }
        if (hasLiveBlast) return false;
        if (equippedPendingStart) {
            return candidateOffenseDamage < Math.max(minDamage + 4.0f, 9.0f);
        }
        if (progress >= 0.65f || (progress > 0.0f && Float.isFinite(remainingTicks) && remainingTicks <= 5.0f)) {
            return true;
        }
        if (progress > 0.0f && candidateOffenseDamage <= 0.0f) {
            return true;
        }
        return shouldPreserveActiveMine(progress, remainingTicks, false, false, candidateOffenseDamage, minDamage);
    }

    public static int stopConfirmWaitTicks(int pingMs) {
        return Math.clamp(Math.max(0, pingMs) / 50 + 5, 5, 16);
    }

    public static float scoreMineCandidate(float unlockedDamage, float currentBestDamage, float mineTicks,
                                           double verticalOffset, boolean continuingSameBlock,
                                           boolean unlocksDirectBase) {
        if (!Float.isFinite(unlockedDamage) || unlockedDamage <= 0.0f) {
            return Float.NEGATIVE_INFINITY;
        }
        float baseline = Float.isFinite(currentBestDamage) && currentBestDamage > 0.0f ? currentBestDamage : 0.0f;
        float gain = Math.max(0.5f, unlockedDamage - baseline);
        float effectiveTicks = Math.max(1.0f, Float.isFinite(mineTicks) ? mineTicks : 20.0f);
        float score = (unlockedDamage * 0.65f + gain * 0.55f) / (effectiveTicks * 0.28f + 1.0f);
        score -= (float) Math.max(0.0, verticalOffset) * 0.25f;
        if (unlocksDirectBase) score += 1.2f;
        if (continuingSameBlock) score += 2.5f;
        return score;
    }

    public static boolean preferMineAlternative(float currentScore, float currentTicks, float currentDamage,
                                                float candidateScore, float candidateTicks, float candidateDamage) {
        if (!Float.isFinite(candidateScore) || !Float.isFinite(candidateTicks) || candidateTicks <= 0) return false;
        if (candidateScore > currentScore + 0.1f) return true;
        return candidateTicks < currentTicks * 0.45f
                && candidateDamage >= Math.max(4.0f, currentDamage * 0.75f);
    }

    public static boolean preferFeetPreparation(float currentDamage, double currentHeight, boolean currentLethal,
                                                float lowerDamage, float preparationTicks, float targetHealth) {
        if (currentLethal || currentDamage >= targetHealth || currentHeight < 0.8
                || !Float.isFinite(preparationTicks) || preparationTicks < 0 || preparationTicks > 12
                || lowerDamage < currentDamage + Math.max(1.5f, currentDamage * 0.20f)) return false;
        return blastCycleTicks(targetHealth, lowerDamage, preparationTicks) + 2
                <= blastCycleTicks(targetHealth, currentDamage, 0);
    }

    public static boolean isFeetLevelBase(double crystalY, double targetFeetY) {
        return crystalY <= targetFeetY + 0.35;
    }

    public static boolean allowElevatedBasePlacement(boolean hasFeetLevelBase, boolean lethal, float enemyDamage,
                                                     float minDamage, boolean coversTargetFeet,
                                                     boolean floatingOverHole, boolean facePlaceLow) {
        if (floatingOverHole) return false;
        if (hasFeetLevelBase && !lethal) return false;
        if (coversTargetFeet && !lethal) {
            if (facePlaceLow) return enemyDamage >= Math.max(minDamage, 3.0f);
            return enemyDamage >= Math.max(minDamage + 2.5f, 7.0f);
        }
        return true;
    }

    public static float scoreBasePlacement(float evalScore, double crystalY, double targetFeetY, double distToTarget,
                                           boolean floorHole, boolean nearWaterFluid, boolean serverAimed,
                                           boolean recentlyMined, boolean coversTargetFeet) {
        float score = evalScore - 0.6f - (float) distToTarget * 0.1f;
        if (isFeetLevelBase(crystalY, targetFeetY)) {
            score += 3.0f;
            if (floorHole) score += 1.2f;
        } else if (crystalY >= targetFeetY + 0.75) {
            score -= 3.0f;
            if (coversTargetFeet) score -= 2.0f;
        }
        if (nearWaterFluid) score += 0.55f;
        if (serverAimed) score += 0.35f;
        if (recentlyMined) score += 2.5f;
        return score;
    }

    public static boolean shouldAttemptTrap(boolean trapEnabled, boolean hasObsidian, boolean supportCooldownActive,
                                            boolean hasPendingBase, int enclosedSides, boolean targetWebbed,
                                            boolean targetEscaping) {
        if (!trapEnabled || !hasObsidian || supportCooldownActive || hasPendingBase) return false;
        if (enclosedSides >= 3) return true;
        if (enclosedSides >= 2 && targetEscaping) return true;
        return targetWebbed && enclosedSides >= 1 && targetEscaping;
    }

    private static float blastCycleTicks(float health, float damage, float preparation) {
        if (damage <= 0) return Float.POSITIVE_INFINITY;
        float hits = (float) Math.ceil(Math.max(1, health) / damage);
        return preparation + 2 + Math.max(0, hits - 1) * 10;
    }

    public static float threatThreshold(float maxSelfDamage, float selfHealth, boolean pressured,
                                        boolean live, boolean offensiveCrystal) {
        float limit = maxSelfDamage > 0 ? maxSelfDamage : 4.0f;
        if (live) {
            if (offensiveCrystal) {
                return Math.max(limit, selfHealth * (pressured ? 0.5f : 0.6f));
            }
            float pct = pressured ? 0.30f : 0.38f;
            return Math.min(limit, Math.max(3.5f, selfHealth * pct));
        }
        float siteFloor = Math.max(4.5f, Math.min(limit, 6.0f));
        float pct = pressured ? 0.45f : 0.60f;
        return Math.max(siteFloor, Math.min(limit + 0.5f, selfHealth * pct));
    }

    public static float scoreGuardPlacement(List<Threat> threats, float maxSelfDamage, float selfHealth, boolean pressured) {
        if (threats.isEmpty()) return 0;
        float worstBefore = 0;
        float worstAfter = 0;
        boolean anyTrigger = false;
        float weightedGain = 0;
        for (Threat threat : threats) {
            worstBefore = Math.max(worstBefore, threat.beforeDamage());
            worstAfter = Math.max(worstAfter, threat.afterDamage());
            float threshold = threatThreshold(maxSelfDamage, selfHealth, pressured, threat.live(), threat.offensive());
            if (threat.beforeDamage() <= threshold && threat.beforeDamage() < selfHealth - 1.5f) continue;
            anyTrigger = true;
            float reduction = threat.beforeDamage() - Math.max(0f, threat.afterDamage());
            if (reduction <= 0.4f) continue;
            float weight = threat.live() ? 3.0f : 1.0f;
            weightedGain += reduction * weight;
            if (threat.beforeDamage() >= selfHealth - 1.0f && threat.afterDamage() < selfHealth - 1.0f) {
                weightedGain += 8.0f;
            }
            if (threat.beforeDamage() > threshold && threat.afterDamage() <= threshold) {
                weightedGain += threat.live() ? 4.0f : 1.5f;
            }
        }
        if (!anyTrigger) return 0;
        if (worstAfter > worstBefore + 0.5f && worstAfter > maxSelfDamage) return 0;
        return weightedGain >= 1.5f ? weightedGain : 0;
    }
}
