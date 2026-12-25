package com.maximasoft.kadrokur.kit;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** One-time purchase "buy once, all ads off": state for the whole app and its dialog, in the phone's language. */
public final class RemoveAds {
    public interface Changed { void onAdsRemoved(boolean owned); }

    private static final Map<String, String[]> TX = new HashMap<>();
    static {
        TX.put("en", new String[]{"Buy once, turn off all ads", "One payment. Every ad gone, forever.", "No banner and no full-screen ads", "Rewards arrive without watching a video", "Not a subscription, you never pay again", "Buy once", "Restore purchase", "Close", "All ads are off. Thank you!", "Payment pending. Ads turn off once it clears.", "Google Play is not available right now. Please try again later.", "No earlier purchase found on this Google account.", "Purchased"});
        TX.put("tr", new String[]{"1 kerelik sat\u0131n al, t\u00fcm reklamlar\u0131 kapat", "Tek \u00f6deme. B\u00fct\u00fcn reklamlar kal\u0131c\u0131 olarak kapan\u0131r.", "Banner ve tam ekran reklam yok", "\u00d6d\u00fcller video izlemeden gelir", "Abonelik de\u011fil, bir daha \u00f6deme yok", "1 kerelik sat\u0131n al", "Sat\u0131n almay\u0131 geri y\u00fckle", "Kapat", "T\u00fcm reklamlar kapand\u0131. Te\u015fekk\u00fcrler!", "\u00d6deme bekleniyor. Onaylan\u0131nca reklamlar kapan\u0131r.", "Google Play \u015fu anda kullan\u0131lam\u0131yor. L\u00fctfen sonra tekrar dene.", "Bu Google hesab\u0131nda \u00f6nceki sat\u0131n alma bulunamad\u0131.", "Sat\u0131n al\u0131nd\u0131"});
        TX.put("es", new String[]{"Compra \u00fanica: quita todos los anuncios", "Un solo pago. Sin anuncios para siempre.", "Sin banners ni anuncios a pantalla completa", "Recompensas sin ver v\u00eddeos", "No es una suscripci\u00f3n", "Comprar una vez", "Restaurar compra", "Cerrar", "Anuncios desactivados. \u00a1Gracias!", "Pago pendiente. Los anuncios se quitar\u00e1n al confirmarse.", "Google Play no est\u00e1 disponible ahora. Int\u00e9ntalo m\u00e1s tarde.", "No hay compras anteriores en esta cuenta.", "Comprado"});
        TX.put("de", new String[]{"Einmal kaufen, alle Werbung aus", "Eine Zahlung. F\u00fcr immer werbefrei.", "Keine Banner, keine Vollbildwerbung", "Belohnungen ohne Video", "Kein Abo, nie wieder zahlen", "Einmal kaufen", "Kauf wiederherstellen", "Schlie\u00dfen", "Alle Werbung ist aus. Danke!", "Zahlung ausstehend. Danach verschwindet die Werbung.", "Google Play ist gerade nicht verf\u00fcgbar. Bitte sp\u00e4ter erneut versuchen.", "Kein fr\u00fcherer Kauf in diesem Konto gefunden.", "Gekauft"});
        TX.put("fr", new String[]{"Achat unique : plus aucune pub", "Un seul paiement. Sans pub pour toujours.", "Ni banni\u00e8re ni pub plein \u00e9cran", "R\u00e9compenses sans regarder de vid\u00e9o", "Pas un abonnement", "Acheter une fois", "Restaurer l'achat", "Fermer", "Toutes les pubs sont d\u00e9sactiv\u00e9es. Merci !", "Paiement en attente. Les pubs dispara\u00eetront ensuite.", "Google Play n'est pas disponible. R\u00e9essaie plus tard.", "Aucun achat trouv\u00e9 sur ce compte.", "Achet\u00e9"});
        TX.put("pt", new String[]{"Compre uma vez, sem an\u00fancios", "Um pagamento. Sem an\u00fancios para sempre.", "Sem banners nem an\u00fancios em tela cheia", "Recompensas sem assistir a v\u00eddeos", "N\u00e3o \u00e9 assinatura", "Comprar uma vez", "Restaurar compra", "Fechar", "An\u00fancios desativados. Obrigado!", "Pagamento pendente. Os an\u00fancios sair\u00e3o ap\u00f3s a confirma\u00e7\u00e3o.", "O Google Play n\u00e3o est\u00e1 dispon\u00edvel agora. Tente mais tarde.", "Nenhuma compra anterior nesta conta.", "Comprado"});
        TX.put("it", new String[]{"Un solo acquisto, via tutta la pubblicit\u00e0", "Un pagamento. Niente pubblicit\u00e0 per sempre.", "Niente banner n\u00e9 annunci a schermo intero", "Premi senza guardare video", "Non \u00e8 un abbonamento", "Acquista una volta", "Ripristina acquisto", "Chiudi", "Pubblicit\u00e0 disattivata. Grazie!", "Pagamento in sospeso. Poi la pubblicit\u00e0 sparir\u00e0.", "Google Play non \u00e8 disponibile. Riprova pi\u00f9 tardi.", "Nessun acquisto precedente su questo account.", "Acquistato"});
        TX.put("pl", new String[]{"Kup raz i wy\u0142\u0105cz wszystkie reklamy", "Jedna p\u0142atno\u015b\u0107. Bez reklam na zawsze.", "Bez baner\u00f3w i reklam pe\u0142noekranowych", "Nagrody bez ogl\u0105dania film\u00f3w", "To nie jest subskrypcja", "Kup raz", "Przywr\u00f3\u0107 zakup", "Zamknij", "Wszystkie reklamy wy\u0142\u0105czone. Dzi\u0119kujemy!", "P\u0142atno\u015b\u0107 oczekuje. Reklamy znikn\u0105 po jej zako\u0144czeniu.", "Google Play jest teraz niedost\u0119pny. Spr\u00f3buj p\u00f3\u017aniej.", "Nie znaleziono zakupu na tym koncie.", "Kupiono"});
        TX.put("ru", new String[]{"\u041e\u0434\u043d\u0430 \u043f\u043e\u043a\u0443\u043f\u043a\u0430 \u2014 \u0432\u0441\u044f \u0440\u0435\u043a\u043b\u0430\u043c\u0430 \u043e\u0442\u043a\u043b\u044e\u0447\u0435\u043d\u0430", "\u041e\u0434\u0438\u043d \u043f\u043b\u0430\u0442\u0451\u0436. \u0411\u0435\u0437 \u0440\u0435\u043a\u043b\u0430\u043c\u044b \u043d\u0430\u0432\u0441\u0435\u0433\u0434\u0430.", "\u041d\u0435\u0442 \u0431\u0430\u043d\u043d\u0435\u0440\u043e\u0432 \u0438 \u043f\u043e\u043b\u043d\u043e\u044d\u043a\u0440\u0430\u043d\u043d\u043e\u0439 \u0440\u0435\u043a\u043b\u0430\u043c\u044b", "\u041d\u0430\u0433\u0440\u0430\u0434\u044b \u0431\u0435\u0437 \u043f\u0440\u043e\u0441\u043c\u043e\u0442\u0440\u0430 \u0432\u0438\u0434\u0435\u043e", "\u042d\u0442\u043e \u043d\u0435 \u043f\u043e\u0434\u043f\u0438\u0441\u043a\u0430", "\u041a\u0443\u043f\u0438\u0442\u044c \u043e\u0434\u0438\u043d \u0440\u0430\u0437", "\u0412\u043e\u0441\u0441\u0442\u0430\u043d\u043e\u0432\u0438\u0442\u044c \u043f\u043e\u043a\u0443\u043f\u043a\u0443", "\u0417\u0430\u043a\u0440\u044b\u0442\u044c", "\u0412\u0441\u044f \u0440\u0435\u043a\u043b\u0430\u043c\u0430 \u043e\u0442\u043a\u043b\u044e\u0447\u0435\u043d\u0430. \u0421\u043f\u0430\u0441\u0438\u0431\u043e!", "\u041f\u043b\u0430\u0442\u0451\u0436 \u043e\u0431\u0440\u0430\u0431\u0430\u0442\u044b\u0432\u0430\u0435\u0442\u0441\u044f. \u0417\u0430\u0442\u0435\u043c \u0440\u0435\u043a\u043b\u0430\u043c\u0430 \u0438\u0441\u0447\u0435\u0437\u043d\u0435\u0442.", "Google Play \u0441\u0435\u0439\u0447\u0430\u0441 \u043d\u0435\u0434\u043e\u0441\u0442\u0443\u043f\u0435\u043d. \u041f\u043e\u043f\u0440\u043e\u0431\u0443\u0439\u0442\u0435 \u043f\u043e\u0437\u0436\u0435.", "\u041f\u043e\u043a\u0443\u043f\u043e\u043a \u043d\u0430 \u044d\u0442\u043e\u043c \u0430\u043a\u043a\u0430\u0443\u043d\u0442\u0435 \u043d\u0435 \u043d\u0430\u0439\u0434\u0435\u043d\u043e.", "\u041a\u0443\u043f\u043b\u0435\u043d\u043e"});
        TX.put("ar", new String[]{"\u0627\u0634\u062a\u0631\u0650 \u0645\u0631\u0629 \u0648\u0627\u062d\u062f\u0629 \u0648\u0623\u0648\u0642\u0641 \u0643\u0644 \u0627\u0644\u0625\u0639\u0644\u0627\u0646\u0627\u062a", "\u062f\u0641\u0639\u0629 \u0648\u0627\u062d\u062f\u0629. \u0628\u0644\u0627 \u0625\u0639\u0644\u0627\u0646\u0627\u062a \u0625\u0644\u0649 \u0627\u0644\u0623\u0628\u062f.", "\u0644\u0627 \u0644\u0627\u0641\u062a\u0627\u062a \u0648\u0644\u0627 \u0625\u0639\u0644\u0627\u0646\u0627\u062a \u0645\u0644\u0621 \u0627\u0644\u0634\u0627\u0634\u0629", "\u0627\u0644\u0645\u0643\u0627\u0641\u0622\u062a \u0628\u062f\u0648\u0646 \u0645\u0634\u0627\u0647\u062f\u0629 \u0641\u064a\u062f\u064a\u0648", "\u0644\u064a\u0633 \u0627\u0634\u062a\u0631\u0627\u0643\u064b\u0627", "\u0634\u0631\u0627\u0621 \u0644\u0645\u0631\u0629 \u0648\u0627\u062d\u062f\u0629", "\u0627\u0633\u062a\u0639\u0627\u062f\u0629 \u0627\u0644\u0634\u0631\u0627\u0621", "\u0625\u063a\u0644\u0627\u0642", "\u062a\u0645 \u0625\u064a\u0642\u0627\u0641 \u0643\u0644 \u0627\u0644\u0625\u0639\u0644\u0627\u0646\u0627\u062a. \u0634\u0643\u0631\u064b\u0627!", "\u0627\u0644\u062f\u0641\u0639 \u0645\u0639\u0644\u0651\u0642. \u0633\u062a\u062e\u062a\u0641\u064a \u0627\u0644\u0625\u0639\u0644\u0627\u0646\u0627\u062a \u0628\u0639\u062f \u0627\u0644\u062a\u0623\u0643\u064a\u062f.", "Google Play \u063a\u064a\u0631 \u0645\u062a\u0627\u062d \u0627\u0644\u0622\u0646. \u062d\u0627\u0648\u0644 \u0644\u0627\u062d\u0642\u064b\u0627.", "\u0644\u0627 \u062a\u0648\u062c\u062f \u0639\u0645\u0644\u064a\u0629 \u0634\u0631\u0627\u0621 \u0633\u0627\u0628\u0642\u0629.", "\u062a\u0645 \u0627\u0644\u0634\u0631\u0627\u0621"});
        TX.put("id", new String[]{"Beli sekali, semua iklan hilang", "Satu kali bayar. Bebas iklan selamanya.", "Tanpa banner dan iklan layar penuh", "Hadiah tanpa menonton video", "Bukan langganan", "Beli sekali", "Pulihkan pembelian", "Tutup", "Semua iklan dimatikan. Terima kasih!", "Pembayaran tertunda. Iklan hilang setelah selesai.", "Google Play sedang tidak tersedia. Coba lagi nanti.", "Tidak ada pembelian sebelumnya.", "Sudah dibeli"});
        TX.put("hi", new String[]{"\u090f\u0915 \u092c\u093e\u0930 \u0916\u0930\u0940\u0926\u0947\u0902, \u0938\u092d\u0940 \u0935\u093f\u091c\u094d\u091e\u093e\u092a\u0928 \u092c\u0902\u0926", "\u090f\u0915 \u092d\u0941\u0917\u0924\u093e\u0928. \u0939\u092e\u0947\u0936\u093e \u0915\u0947 \u0932\u093f\u090f \u0935\u093f\u091c\u094d\u091e\u093e\u092a\u0928 \u0928\u0939\u0940\u0902.", "\u0915\u094b\u0908 \u092c\u0948\u0928\u0930 \u092f\u093e \u092b\u093c\u0941\u0932-\u0938\u094d\u0915\u094d\u0930\u0940\u0928 \u0935\u093f\u091c\u094d\u091e\u093e\u092a\u0928 \u0928\u0939\u0940\u0902", "\u0935\u0940\u0921\u093f\u092f\u094b \u0926\u0947\u0916\u0947 \u092c\u093f\u0928\u093e \u0907\u0928\u093e\u092e", "\u092f\u0939 \u0938\u0926\u0938\u094d\u092f\u0924\u093e \u0928\u0939\u0940\u0902 \u0939\u0948", "\u090f\u0915 \u092c\u093e\u0930 \u0916\u0930\u0940\u0926\u0947\u0902", "\u0916\u0930\u0940\u0926\u093e\u0930\u0940 \u092c\u0939\u093e\u0932 \u0915\u0930\u0947\u0902", "\u092c\u0902\u0926 \u0915\u0930\u0947\u0902", "\u0938\u092d\u0940 \u0935\u093f\u091c\u094d\u091e\u093e\u092a\u0928 \u092c\u0902\u0926. \u0927\u0928\u094d\u092f\u0935\u093e\u0926!", "\u092d\u0941\u0917\u0924\u093e\u0928 \u0932\u0902\u092c\u093f\u0924 \u0939\u0948.", "Google Play \u0905\u092d\u0940 \u0909\u092a\u0932\u092c\u094d\u0927 \u0928\u0939\u0940\u0902 \u0939\u0948.", "\u0915\u094b\u0908 \u092a\u093f\u091b\u0932\u0940 \u0916\u0930\u0940\u0926\u093e\u0930\u0940 \u0928\u0939\u0940\u0902 \u092e\u093f\u0932\u0940.", "\u0916\u0930\u0940\u0926\u093e \u0917\u092f\u093e"});
        TX.put("ja", new String[]{"\u4e00\u5ea6\u306e\u8cfc\u5165\u3067\u3059\u3079\u3066\u306e\u5e83\u544a\u3092\u30aa\u30d5", "\u4e00\u56de\u6255\u3044\u3067\u3001\u305a\u3063\u3068\u5e83\u544a\u306a\u3057\u3002", "\u30d0\u30ca\u30fc\u3082\u5168\u753b\u9762\u5e83\u544a\u3082\u306a\u3057", "\u52d5\u753b\u3092\u898b\u305a\u306b\u5831\u916c\u3092\u7372\u5f97", "\u5b9a\u671f\u8cfc\u5165\u3067\u306f\u3042\u308a\u307e\u305b\u3093", "\u4e00\u5ea6\u3060\u3051\u8cfc\u5165", "\u8cfc\u5165\u3092\u5fa9\u5143", "\u9589\u3058\u308b", "\u3059\u3079\u3066\u306e\u5e83\u544a\u3092\u30aa\u30d5\u306b\u3057\u307e\u3057\u305f\u3002\u3042\u308a\u304c\u3068\u3046!", "\u652f\u6255\u3044\u4fdd\u7559\u4e2d\u3067\u3059\u3002\u5b8c\u4e86\u5f8c\u306b\u5e83\u544a\u304c\u6d88\u3048\u307e\u3059\u3002", "Google Play \u3092\u5229\u7528\u3067\u304d\u307e\u305b\u3093\u3002\u5f8c\u3067\u304a\u8a66\u3057\u304f\u3060\u3055\u3044\u3002", "\u4ee5\u524d\u306e\u8cfc\u5165\u304c\u898b\u3064\u304b\u308a\u307e\u305b\u3093\u3002", "\u8cfc\u5165\u6e08\u307f"});
        TX.put("ko", new String[]{"\ud55c \ubc88 \uad6c\ub9e4\ub85c \ubaa8\ub4e0 \uad11\uace0 \ub044\uae30", "\ud55c \ubc88 \uacb0\uc81c. \ud3c9\uc0dd \uad11\uace0 \uc5c6\uc74c.", "\ubc30\ub108\uc640 \uc804\uba74 \uad11\uace0 \uc5c6\uc74c", "\ub3d9\uc601\uc0c1 \uc5c6\uc774 \ubcf4\uc0c1 \ubc1b\uae30", "\uad6c\ub3c5\uc774 \uc544\ub2d9\ub2c8\ub2e4", "\ud55c \ubc88 \uad6c\ub9e4", "\uad6c\ub9e4 \ubcf5\uc6d0", "\ub2eb\uae30", "\ubaa8\ub4e0 \uad11\uace0\uac00 \uaebc\uc84c\uc2b5\ub2c8\ub2e4. \uac10\uc0ac\ud569\ub2c8\ub2e4!", "\uacb0\uc81c \ub300\uae30 \uc911\uc785\ub2c8\ub2e4. \uc644\ub8cc\ub418\uba74 \uad11\uace0\uac00 \uc0ac\ub77c\uc9d1\ub2c8\ub2e4.", "Google Play\ub97c \uc0ac\uc6a9\ud560 \uc218 \uc5c6\uc2b5\ub2c8\ub2e4. \ub098\uc911\uc5d0 \ub2e4\uc2dc \uc2dc\ub3c4\ud558\uc138\uc694.", "\uc774\uc804 \uad6c\ub9e4\uac00 \uc5c6\uc2b5\ub2c8\ub2e4.", "\uad6c\ub9e4 \uc644\ub8cc"});
        TX.put("zh", new String[]{"\u4e00\u6b21\u8d2d\u4e70,\u5173\u95ed\u6240\u6709\u5e7f\u544a", "\u4e00\u6b21\u4ed8\u6b3e,\u6c38\u4e45\u65e0\u5e7f\u544a\u3002", "\u6ca1\u6709\u6a2a\u5e45\u548c\u5168\u5c4f\u5e7f\u544a", "\u65e0\u9700\u89c2\u770b\u89c6\u9891\u5373\u53ef\u83b7\u5f97\u5956\u52b1", "\u4e0d\u662f\u8ba2\u9605", "\u4e00\u6b21\u6027\u8d2d\u4e70", "\u6062\u590d\u8d2d\u4e70", "\u5173\u95ed", "\u6240\u6709\u5e7f\u544a\u5df2\u5173\u95ed\u3002\u8c22\u8c22!", "\u4ed8\u6b3e\u5904\u7406\u4e2d,\u5b8c\u6210\u540e\u5e7f\u544a\u5c06\u6d88\u5931\u3002", "Google Play \u6682\u4e0d\u53ef\u7528,\u8bf7\u7a0d\u540e\u518d\u8bd5\u3002", "\u672a\u627e\u5230\u4ee5\u524d\u7684\u8d2d\u4e70\u8bb0\u5f55\u3002", "\u5df2\u8d2d\u4e70"});
        TX.put("in", TX.get("id"));
    }

    private static BillingManager billing;
    private static Context app;
    private static final List<Changed> listeners = new ArrayList<>();
    private static Dialog dialog;
    private static TextView buy, restore, msg;

    /** Call once from Application.onCreate, before any ad is requested. */
    public static void init(Context c) {
        if (billing != null) return;
        app = c.getApplicationContext();
        billing = new BillingManager(app, RemoveAds::onBilling);
        billing.start();
    }

    public static boolean owned() { return billing != null && billing.isOwned(); }

    public static void addListener(Changed l) { listeners.add(l); }
    public static void removeListener(Changed l) { listeners.remove(l); }

    private static String tx(Context c, int i) {
        Locale l = c.getResources().getConfiguration().getLocales().get(0);
        String[] t = TX.get(l.getLanguage());
        return (t == null ? TX.get("en") : t)[i];
    }

    /** "Buy once, turn off all ads" (or "Purchased" once it is bought). */
    public static String label(Context c) { return owned() ? tx(c, 12) + " \u2713" : tx(c, 0); }

    private static void onBilling(String state) {
        int say = "owned".equals(state) ? 8 : "pending".equals(state) ? 9 : "error".equals(state) ? 10 : "none".equals(state) ? 11 : -1;
        if (say >= 0 && msg != null) msg.setText(tx(msg.getContext(), say));
        sync();
        if ("owned".equals(state) || "revoked".equals(state))
            for (Changed l : new ArrayList<>(listeners)) l.onAdsRemoved(owned());
    }

    private static void sync() {
        if (buy == null) return;
        Context c = buy.getContext();
        String p = billing.price();
        buy.setText(owned() ? tx(c, 12) + " \u2713" : tx(c, 5) + (p.isEmpty() ? "" : " \u00b7 " + p));
        buy.setEnabled(!owned());
        buy.setAlpha(owned() ? .65f : 1f);
        restore.setVisibility(owned() ? View.GONE : View.VISIBLE);
    }

    private static TextView text(Activity a, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(a);
        t.setText(s); t.setTextSize(sp); t.setTextColor(color); t.setGravity(Gravity.CENTER);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private static GradientDrawable round(float r, int stroke, int strokeColor, int... colors) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, colors);
        g.setCornerRadius(r);
        if (stroke > 0) g.setStroke(stroke, strokeColor);
        return g;
    }

    public static void open(Activity a) {
        if (billing == null || a.isFinishing()) return;
        close();
        final float d = a.getResources().getDisplayMetrics().density;
        LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (22 * d);
        card.setPadding(pad, pad, pad, (int) (12 * d));
        card.setBackground(round(26 * d, (int) (2 * d), 0x55FFFFFF, 0xFF24344F, 0xFF131C2E));
        card.addView(text(a, tx(a, 0), 21, Color.WHITE, true));
        TextView sub = text(a, tx(a, 1), 14.5f, 0xFFB9C9E4, false);
        sub.setPadding(0, (int) (6 * d), 0, (int) (12 * d));
        card.addView(sub);
        for (int i = 2; i < 5; i++) {
            TextView li = text(a, "\u2713  " + tx(a, i), 15, 0xFFE9F1FF, false);
            li.setGravity(Gravity.START);
            li.setPadding(0, (int) (4 * d), 0, (int) (4 * d));
            card.addView(li);
        }
        buy = text(a, "", 18, 0xFF3B2300, true);
        buy.setBackground(round(18 * d, (int) (1.5f * d), 0x99FFFFFF, 0xFFFFE08A, 0xFFF2A92B));
        buy.setPadding((int) (12 * d), (int) (14 * d), (int) (12 * d), (int) (14 * d));
        buy.setElevation(5 * d);
        buy.setOnClickListener(v -> billing.buy(a));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = (int) (16 * d);
        card.addView(buy, lp);
        restore = text(a, tx(a, 6), 14.5f, 0xFF9FC2FF, true);
        restore.setPadding(0, (int) (13 * d), 0, (int) (9 * d));
        restore.setOnClickListener(v -> billing.restore());
        card.addView(restore);
        TextView cls = text(a, tx(a, 7), 14.5f, 0xFFB9C9E4, false);
        cls.setPadding(0, (int) (9 * d), 0, (int) (9 * d));
        cls.setOnClickListener(v -> close());
        card.addView(cls);
        msg = text(a, "", 13.5f, 0xFFFFD98A, false);
        card.addView(msg);

        ScrollView sv = new ScrollView(a);
        sv.addView(card);
        Dialog dl = new Dialog(a);
        dl.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dl.setContentView(sv);
        dl.setOnDismissListener(x -> { if (dialog == x) { dialog = null; buy = null; restore = null; msg = null; } });
        Window w = dl.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout((int) Math.min(a.getResources().getDisplayMetrics().widthPixels * .9f, 400 * d), ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setDimAmount(.72f);
        }
        dialog = dl;
        sync();
        dl.show();
    }

    public static void close() {
        Dialog x = dialog;
        if (x != null) try { x.dismiss(); } catch (Exception ignored) { }
    }

    private RemoveAds() { }
}
