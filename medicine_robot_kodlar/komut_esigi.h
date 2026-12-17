#pragma once
#include <math.h>
// This is command hysteresis, NOT measured wheel-motion feedback.
struct CommandGate {
  bool active=false; int direction=0;
  void reset(){active=false;direction=0;}
  float apply(float raw,float maximum,float floor,float on,float off){
    if(!isfinite(raw)||!isfinite(maximum)||!isfinite(floor)||!isfinite(on)||!isfinite(off)||
       maximum<=on||on<=off||off<0||floor<0||floor>maximum||raw==0){reset();return 0;}
    int sign=raw>0?1:-1;float mag=fminf(fabsf(raw),maximum);
    if(active&&sign!=direction){reset();return 0;} // one zero step on reversal
    if(active&&mag<=off){reset();return 0;}
    if(!active){if(mag<on)return 0;active=true;direction=sign;}
    float scaled=floor+fmaxf(0,mag-on)/(maximum-on)*(maximum-floor);
    return sign*fminf(scaled,maximum);
  }
};
