package com.example.jylos.plugin.builtin.bases;

import java.util.List;

/**
 * The files a base runs over, and what the evaluator needs from the vault.
 *
 * @author Edu Díaz (RGiskard7)
 * @since 2.9.0
 */
interface BasesSource extends BasesEvaluator.Vault {

    /** Every file of the vault a base can show, in no particular order. */
    List<BasesFile> files();
}
