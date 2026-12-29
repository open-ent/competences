package fr.openent.competences.utils;

import io.vertx.core.http.HttpServerRequest;

/** En-tête « Content-Disposition » des PDF : téléchargement par défaut, affichage dans la page avec « ?inline=true ». */
public final class PdfDisposition {
    private PdfDisposition() {
    }

    /**
     * À l'affichage, aucun nom n'est imposé : il l'emporterait sur celui du lien de téléchargement (« bulletin-Dupont-Alice.pdf »).
     * Exemple : « true » -> « inline » ; sinon « attachment; filename=bulletin.pdf ».
     */
    static String of(String inline, String fileName) {
        return "true".equals(inline) ? "inline" : "attachment; filename=" + fileName;
    }

    public static String of(HttpServerRequest request, String fileName) {
        return of(request.params().get("inline"), fileName);
    }
}
