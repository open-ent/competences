package fr.openent.competences.service;

import io.vertx.core.Future;
import io.vertx.core.json.JsonObject;

/**
 * Envoi par e-mail du bulletin périodique aux responsables. Le bulletin envoyé est le PDF déjà
 * généré (archive du bulletin de l'élève pour la période) ; le message part par le circuit du
 * publipostage du module Présences (habillage, réglage d'établissement, journal).
 */
public interface BulletinMailService {

    /**
     * @param request {@code structure}, {@code classe}, {@code period} (identifiant de période),
     *                {@code periodLabel}, {@code studentIds}, {@code author} ({@code id}, {@code name}),
     *                {@code domain}, {@code locale}, {@code baseUrl}
     * @return compte rendu : {@code disabled} (envoi non activé par l'établissement), {@code sent}
     * (élève, adresses), {@code withoutContact} (élèves sans responsable joignable),
     * {@code withoutBulletin} (élèves dont le bulletin n'est pas encore généré), {@code failed}
     */
    Future<JsonObject> send(JsonObject request);
}
