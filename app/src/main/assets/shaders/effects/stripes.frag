void main() {
            vec4 texColor = texture2DCv(inputImg.texture,acScreenNorm);
            vec2 st;
            if(screenSpace) {
                st = acScreenNorm;
                st.y = 1.0  - st.y;
                st -= 0.5;
                st.x *= acScreenSize.x/acScreenSize.y;
            } else {
                st = ((vec2(acScreenNorm.x,1.0-acScreenNorm.y)*acScreenSize)-acLayerCenter)/length(acLayerSize);
            }
            //st /= st.y;
            //st /= acLayerSize.y;
            float a = angle * 0.0174533;
            st *= mat2(
                sin(a), -cos(a),
                cos(a), sin(a)
            );
            float p = mod(st.x*amount+phase,1.0);
            p = smoothstep(width,width-smoothing,p)*smoothstep(0.0,smoothing,p);
            vec4 c = color * p;
            if( punchout ) {
                gl_FragColor = texColor * (1.0-p);
            } else {
                c *= texColor.a;
                gl_FragColor = c + (texColor*(1.0-c.a));
            }
        }
