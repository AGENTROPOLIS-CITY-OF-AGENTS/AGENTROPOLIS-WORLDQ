"""STRATA54/FILAMENT54 reference: conservative fixed-grid quantization of synthetic millimetres.
No actual GIS projection and no authority inferred from scene reconstruction."""
import struct
STEP=10
def project(x,y,u):
    if any(type(v) is not int for v in (x,y,u)) or max(abs(x),abs(y),u)>100000000 or u<0:raise ValueError("SYNTHETIC_COORDINATES")
    qx=((x+STEP//2)//STEP)*STEP; qy=((y+STEP//2)//STEP)*STEP
    # Worst-case per-axis half-step uncertainty; never authorizes extra area.
    packed=struct.pack(">iiI",qx,qy,u+STEP//2)
    qx,qy,qu=struct.unpack(">iiI",packed)
    return {"x_mm":qx,"y_mm":qy,"uncertainty_mm":qu,"packed_hex":packed.hex(),"step_mm":STEP}
def check(c):
    a=c["anchor"]
    if not a:return "ANCHOR_MISSING"
    try:c["projection"]=project(a["x_mm"],a["y_mm"],a["uncertainty_mm"])
    except (ValueError,KeyError,struct.error):return "PROJECTION_INVALID"
    return None
