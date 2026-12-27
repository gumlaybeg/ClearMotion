vec4 newLayer( vec4 a, vec4 b) { return a * (1. - b.a) + b;  }
    mat2 rot2m(float a){ float s = sin(a); float c = cos(a); return mat2(c, -s, s, c); }
    vec2 l2s( vec2 v ) { return (vec4(v,0.,1.)*acLayerToScreen).xy; }
    #define fragCoord gl_FragCoord.xy
    
   /////////////////////////
   

   
   /////////////////////////
    void main ()
    {
            
        vec4 texColor = texture2DCv(inputImg.texture,acScreenNorm);
        vec4 texColorX = vec4(0.0,0.0,0.0,1.0) * texColor.a;
        
        vec2 image_size = getTexSize(inputImg.size);
        vec2 iResolution = vec2(acScreenSize.x, acScreenSize.y);
        vec3 iMouse = vec3(0.5, 0.5, 0.5);
        float iTime = autop? PROGRESS + (acTime*SPEED) : PROGRESS;
        
        vec2 umefx;
        umefx = acScreenNorm; 
        // umefx = ((vec2(acScreenNorm.x,1.0-acScreenNorm.y)*acScreenSize)-acLayerCenter)/acLayerSize;
        // umefx.y*=acLayerSize.y/acLayerSize.x;
        
        umefx /= scale;
        umefx *= rot2m((0.0+angle)*0.0174533);
        umefx += vec2((0.0+position.x), (0.0+position.y))*vec2(-1.,1.)/500.;
        vec2 scaleVec;
        scaleVec = vec2(scale*stretch.x,scale*stretch.y);
        umefx /= scaleVec;
        
        /////////////////////////
        
    	vec4 fragColor;
    	
    	    vec4 O;
             float time = iTime;
             time = mod(time, 3.5);//comment out this line if you dont want it to repeat
             if (time > 3.5)
                 O = vec4(0.0,0.0,0.0,0.0);
             else
             {
                 vec2 p = umefx;
                 // vec2 p = uv.xy / iResolution.xy;
                 float melt = time * 0.2;
                 float stretch = sin(((p.x*W1)) * 10.0) * time * F1;
                 stretch += sin(((p.x*W2)) * 10.0) * time * F2;
                 stretch += sin(((p.x*W3)) * 10.0) * time * F3;
                 // float stretch = sin(((p.x*0.5)) * 10.0) * time * 0.2;
                 // stretch += sin(((p.x*1.3)) * 10.0) * time * 0.1;
                 // stretch += sin(((p.x*2.4)) * 10.0) * time * 0.05;
                 vec2 offset = vec2(0., (stretch * stretch) + ((melt * melt * melt) * GRV));
                 p += offset;
                 vec4 video = vec4(texture2DCv(inputImg.texture,p));
                 if (p.y > 1.0 || p.x < 0.0 || p.x > 1.0 || p.y < 0.0)
                     O = vec4(0.0,0.0,0.0,0.0);
                 else
                     O = video;
             }
        
            
    	gl_FragColor = overdraw?O : O * texColor.a;
    	// gl_FragColor = mix(texColor, resultfinal, alpha) * texColor.a;
    	// }
    }
