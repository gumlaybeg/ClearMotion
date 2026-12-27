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
        umefx = acScreenNorm.st; 
        
        /////////////////////////
        
    	vec4 fragColor;
    	
             vec2 uv = umefx;
             vec2 c_uv = uv - 0.5;
             vec2 t_uv = uv;
             
             t_uv.y += mod(uv.y*0.005+iTime*0.001, 0.005)-.0;
             // t_uv.y += mod(uv.y*0.005+iTime*0.001, 0.005)-.01;
             
             float intensity = ITS;
             float waves = sin((uv.y+iTime/ (16.0 - SPD))*AMT)*intensity + (1.-intensity);
             // float waves = sin((uv.y+iTime/SPD)*AMT)*intensity + (1.-intensity);
         
             vec3 col = texture2DCv(inputImg.texture,t_uv).rgb;
             col *= vec3(waves);
             
             fragColor = vec4(col,1.0);
        
    	    vec4 factor = mix(texColorX,fragColor,alpha);

        vec4 resultfinal;
          if( blendMode==0 ) { resultfinal = (factor * hardness) * texColor.a; }
          else if( blendMode==1 ) { factor *= hardness;
            vec4 c = factor + vec4(1.)*(1.-factor.a);
            resultfinal = vec4((texColor.rgb/texColor.a)*c.rgb,1.0) * texColor.a; }
            // resultfinal = min(factor, texColor) * texColor.a; }
          else if( blendMode==2 ) { factor *= hardness; 
            resultfinal = vec4( 1.-((1.-(texColor.rgb/texColor.a))*(1.-factor.rgb)),1.0) * texColor.a; }
              // resultfinal = max(factor, texColor) * texColor.a; }
          else if( blendMode==3 ) { factor *= hardness; resultfinal = (newLayer(texColor, factor) * hardness) * texColor.a; }
            
    	gl_FragColor = mix(texColor, resultfinal, alpha) * texColor.a;
    	// }
    }
