package diarios.desktop;

public final class TamanhoDaJanela {

    private static final double LARGURA_IDEAL = 1280;
    private static final double ALTURA_IDEAL = 800;
    private static final double LARGURA_MINIMA = 940;
    private static final double ALTURA_MINIMA = 540;
    private static final double MOLDURA = 40;

    private final double largura;
    private final double altura;
    private final double larguraMinima;
    private final double alturaMinima;
    private final boolean maximizada;

    private TamanhoDaJanela(double larguraUtil, double alturaUtil) {
        largura = Math.min(LARGURA_IDEAL, larguraUtil - MOLDURA);
        altura = Math.min(ALTURA_IDEAL, alturaUtil - MOLDURA);
        larguraMinima = Math.min(LARGURA_MINIMA, larguraUtil);
        alturaMinima = Math.min(ALTURA_MINIMA, alturaUtil);
        maximizada = largura < LARGURA_IDEAL || altura < ALTURA_IDEAL;
    }

    public static TamanhoDaJanela para(double larguraUtil, double alturaUtil) {
        return new TamanhoDaJanela(larguraUtil, alturaUtil);
    }

    public double getLargura()        { return largura; }
    public double getAltura()         { return altura; }
    public double getLarguraMinima()  { return larguraMinima; }
    public double getAlturaMinima()   { return alturaMinima; }

    public boolean isMaximizada()     { return maximizada; }
}
