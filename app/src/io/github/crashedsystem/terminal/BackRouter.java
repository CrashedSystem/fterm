package io.github.crashedsystem.terminal;

/**
 * What Back means right now.
 *
 * <p>The activity held this decision inline, which was fine while there were two cases and
 * wrong as soon as there were three: a find bar, a settings sheet that is itself two levels
 * deep, and the terminal. Each of those has to be consulted in the right order, and the order
 * is the whole behaviour - "innermost surface first" is not obvious from a chain of ifs buried
 * in a lifecycle override, and the two entry points into Back (the API 33+ callback and
 * {@code onBackPressed}) had already drifted apart once because of it.
 *
 * <p>So the decision is data: a list of layers from the inside out, each answering "did you
 * take it?". The activity supplies them; this asks in order and reports whether anything
 * consumed the press. Adding a surface means adding one entry, not editing an if-chain.
 */
final class BackRouter {

    /** One thing drawn on top of the terminal that Back can close or step through. */
    interface Layer {
        /**
         * @return true when this layer consumed the press - it closed, or went up a level
         */
        boolean onBack();
    }

    private BackRouter() {
    }

    /**
     * Offer Back to each layer, innermost first.
     *
     * @param layers in order from the top of the screen downward; nulls are skipped so a
     *               caller can pass an optional surface without checking it
     * @return true when a layer consumed the press; false means Back falls through to the
     *         terminal, which is the caller's decision
     */
    static boolean route(Layer... layers) {
        if (layers == null) return false;
        for (Layer layer : layers) {
            if (layer != null && layer.onBack()) return true;
        }
        return false;
    }
}
