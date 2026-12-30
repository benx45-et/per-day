# Writes one background for every widget style and shape.
STYLES = {"ocean": ("#010E4A", "#216CFF"), "sunset": ("#A8350A", "#E8720C"), "forest": ("#063D2A", "#0E8A55"),
          "berry": ("#3B0F5C", "#B0306F"), "night": ("#0B0B14", "#2E2E48")}
SHAPES = {"round": 28, "square": 8, "capsule": 56}
for s, (a, b) in STYLES.items():
    for h, r in SHAPES.items():
        open(f"app/src/main/res/drawable/w_{s}_{h}.xml", "w").write(
            '<shape xmlns:android="http://schemas.android.com/apk/res/android">\n'
            f'    <gradient android:angle="0" android:startColor="{a}" android:endColor="{b}" />\n'
            f'    <corners android:radius="{r}dp" />\n</shape>\n')
