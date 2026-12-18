package fr.plancraft.placement;

/** Filtre de couches : tout afficher, une seule couche, ou toutes les couches jusqu'à une hauteur. */
public record LayerFilter(Mode mode, int layer) {
	public enum Mode {
		ALL("layers.all"),
		SINGLE("layers.single"),
		BELOW("layers.below");

		/** Clé de traduction (voir Lang). */
		public final String key;

		Mode(String key) {
			this.key = key;
		}
	}

	public static final LayerFilter ALL = new LayerFilter(Mode.ALL, 0);

	public boolean shows(int ly) {
		return switch (mode) {
			case ALL -> true;
			case SINGLE -> ly == layer;
			case BELOW -> ly <= layer;
		};
	}
}
