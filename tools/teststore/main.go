// Local test server for slot: Zapstore's own relay and file server, without AI enrichment.
package main

import (
	"context"
	"fmt"
	"net/http"
	"os"
	"path/filepath"

	"github.com/zapstore/relay/pkg/blossom"
	"github.com/zapstore/relay/pkg/catalog"
	"github.com/zapstore/relay/pkg/config"
	"github.com/zapstore/relay/pkg/policy"
	"github.com/zapstore/relay/pkg/rate"
	"github.com/zapstore/relay/pkg/relay"
)

func must(err error) {
	if err != nil {
		fmt.Fprintln(os.Stderr, "localtest:", err)
		os.Exit(1)
	}
}

func main() {
	ctx := context.Background()
	cfg, err := config.Load()
	must(err)
	dir := cfg.Sys.Dir
	must(os.MkdirAll(dir, 0o755))
	relayDB, err := relay.NewDB(filepath.Join(dir, "relay.db"))
	must(err)
	cfg.Blossom.Dir = filepath.Join(dir, "blossom")
	cfg.Relay.APKCacheDir = filepath.Join(dir, "apk-cache")
	blossomDB, err := blossom.NewDB(filepath.Join(dir, "blossom.db"))
	must(err)
	signer, err := catalog.OpenSigner(ctx, cfg.Catalog.SignWith)
	must(err)
	cfg.Relay.Info.Pubkey = signer.PubKey
	limiter := rate.NewLimiter(cfg.Limiter)
	pol, err := policy.Open(relayDB.DB)
	must(err)
	gate := policy.NewGate(pol, signer.PubKey, nil)
	rel, err := relay.Setup(cfg.Relay, limiter, pol, gate, relayDB, blossom.NewBytes(cfg.Blossom, blossomDB), nil, false)
	must(err)
	blobs, err := blossom.Setup(cfg.Blossom, limiter, pol, gate, blossomDB, rel, false)
	must(err)
	http.HandleFunc("/allow", func(w http.ResponseWriter, r *http.Request) {
		pub, err := policy.Normalize(policy.KindNostr, r.URL.Query().Get("id"))
		if err == nil {
			err = pol.Allow(r.Context(), pub.ID)
		}
		fmt.Fprintln(w, "allow:", err)
	})
	go func() { must(http.ListenAndServe("127.0.0.1:3337", nil)) }()
	go func() { must(blobs.StartAndServe(ctx, cfg.Blossom.Address)) }()
	must(rel.StartAndServe(ctx, cfg.Relay.Address, rel.Handler()))
}
