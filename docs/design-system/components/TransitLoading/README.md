# TransitLoading

The Material 3 Expressive morphing loading indicator, plain or contained; a static progress ring when animations are off.

**The consumer provides** `contained` (full-screen loading uses the contained 64px version; inline uses 56px).

- Reads `LocalReducedMotion`: with system animations disabled it shows a fixed circular progress instead of the morph.
- This preview is a static stand-in: the morph is a Compose component with no web equivalent here.
