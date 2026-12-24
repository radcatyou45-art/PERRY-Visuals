# PERRY Visuals Fabric mod — Minecraft 1.21.11

Source project for Fabric Loader. Configuration: `%USERPROFILE%\.perryvisuals\perry_config.json`. Open ClickGUI with Right Shift. Build with `gradle build`; output is in `build/libs/`.

Implemented in this source: Right Shift ClickGUI, JSON settings persistence, hit particles, full-bright toggle, watermark/FPS, keystrokes, potion count, target label/health, and crosshair overlay. The settings switches for Custom Hitboxes, Custom Hand and Aspect Ratio are included in the config/UI but their renderer hooks are not yet implemented in this stage.


### Active client mixin handlers
- `EntityHitboxMixin`: client entity bounding-box scale, configured by `customHitboxes` and `hitboxScale`.
- `HeldItemRendererMixin`: first-person held item/hand scale, configured by `customHand` and `handScale`.
- `GameRendererAspectMixin`: projection aspect ratio, configured by `aspectRatio` and `aspectRatioValue`.

Mixin config: `src/main/resources/perryvisuals.mixins.json`. The features are client-side only; hitbox scaling does not modify server-side hit detection.
